package ru.sk48.poster.vk

import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject
import ru.sk48.poster.Http
import ru.sk48.poster.LayoutMode
import java.io.File

/** Thin VK API client: wall photos upload, wall.post, read-back verification. */
object VkApi {

    private const val API_VERSION = "5.199"
    private const val BASE = "https://api.vk.com/method/"
    private const val UPLOAD_ATTEMPTS = 5

    class VkException(message: String, val code: Int = 0) : Exception(message)

    /** Transient upload fault: redo the whole getWallUploadServer -> upload -> save chain. */
    private class RetryableUpload(message: String) : Exception(message)

    fun call(token: String, method: String, params: Map<String, String>): JSONObject {
        val form = FormBody.Builder()
        for ((key, value) in params) form.add(key, value)
        form.add("v", API_VERSION)
        val request = Request.Builder()
            .url(BASE + method)
            .post(form.build())
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        Http.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (e: Exception) {
                throw VkException("VK API вернул не JSON (HTTP ${response.code})")
            }
            val error = json.optJSONObject("error")
            if (error != null) {
                val code = error.optInt("error_code")
                throw VkException(describeError(code, error.optString("error_msg")), code)
            }
            return json
        }
    }

    fun usersGet(token: String): Pair<Long, String> {
        val json = call(token, "users.get", emptyMap())
        val row = json.optJSONArray("response")?.optJSONObject(0)
            ?: throw VkException("VK не вернул данные аккаунта")
        val id = row.optLong("id")
        val name = (row.optString("first_name") + " " + row.optString("last_name")).trim()
        return id to name
    }

    fun isAdmin(token: String, groupId: Long) = managedName(token, groupId) != null

    fun managedName(token: String, groupId: Long): String? {
        val json = call(token, "groups.getById", mapOf("group_id" to groupId.toString()))
        return ru.sk48.poster.Groups.managedName(json, groupId)
    }

    /**
     * Uploads one picture and returns the attachment string photo<owner>_<id>[_<key>].
     * Retries the whole chain with backoff: VK sometimes answers HTTP 200 with an empty
     * "photo" field, and upload servers occasionally die (500).
     */
    fun uploadPhoto(token: String, groupId: Long, file: File): String {
        var last = "нет попыток"
        var delayMs = 1500L
        for (attempt in 1..UPLOAD_ATTEMPTS) {
            try {
                return uploadPhotoOnce(token, groupId, file)
            } catch (e: RetryableUpload) {
                last = e.message ?: "ошибка загрузки"
            } catch (e: VkException) {
                if (e.code == 6 || e.code == 9 || e.code == 10 || e.code == 118 || e.code == 121) {
                    last = e.message ?: "ошибка VK"
                } else {
                    throw e
                }
            }
            if (attempt < UPLOAD_ATTEMPTS) {
                try {
                    Thread.sleep(delayMs)
                } catch (ignored: InterruptedException) {
                }
                delayMs *= 2
            }
        }
        throw VkException("Не удалось загрузить фото: $last")
    }

    private fun uploadPhotoOnce(token: String, groupId: Long, file: File): String {
        val serverRes = call(token, "photos.getWallUploadServer", mapOf("group_id" to groupId.toString()))
        val server = serverRes.optJSONObject("response")
            ?: throw RetryableUpload("нет ответа getWallUploadServer")
        val uploadUrl = server.optString("upload_url")
        if (uploadUrl.isEmpty()) throw RetryableUpload("пустой upload_url")

        // The multipart field MUST be named "photo": VK silently ignores other names.
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("photo", "photo.jpg", file.asRequestBody("image/jpeg".toMediaType()))
            .build()
        val uploadRequest = Request.Builder().url(uploadUrl).post(body).build()
        val uploadText = Http.client.newCall(uploadRequest).execute().use { it.body?.string().orEmpty() }
        val uploaded = try {
            JSONObject(uploadText)
        } catch (e: Exception) {
            throw RetryableUpload("ответ upload-сервера не JSON")
        }
        val photoRaw = uploaded.opt("photo")
        val photoValue: String = when (photoRaw) {
            null -> ""
            is JSONArray -> if (photoRaw.length() == 0) "" else photoRaw.toString()
            else -> photoRaw.toString()
        }
        if (photoValue.isEmpty() || photoValue == "[]" || photoValue == "null") {
            throw RetryableUpload("VK вернул пустое поле photo")
        }

        val saved = call(
            token, "photos.saveWallPhoto", mapOf(
                "group_id" to groupId.toString(),
                "server" to uploaded.optString("server"),
                "photo" to photoValue,
                "hash" to uploaded.optString("hash")
            )
        )
        val rows = saved.optJSONArray("response")
        if (rows == null || rows.length() == 0) throw RetryableUpload("saveWallPhoto вернул пустой список")
        val photo = rows.getJSONObject(0)
        var attachment = "photo" + photo.optLong("owner_id") + "_" + photo.optLong("id")
        val accessKey = photo.optString("access_key")
        if (accessKey.isNotEmpty()) attachment += "_$accessKey"
        return attachment
    }

    /** Publishes the wall post and returns its post_id. */
    fun postWall(
        token: String,
        groupId: Long,
        message: String,
        attachments: List<String>,
        layout: LayoutMode
    ): Long {
        val params = mutableMapOf(
            "owner_id" to "-$groupId",
            "from_group" to "1",
            "message" to message
        )
        if (attachments.isNotEmpty()) params["attachments"] = attachments.joinToString(",")
        if (layout == LayoutMode.GRID) params["primary_attachments_mode"] = "grid"
        val response = call(token, "wall.post", params)
        val postId = response.optJSONObject("response")?.optLong("post_id") ?: 0L
        if (postId <= 0L) throw VkException("wall.post не вернул post_id")
        return postId
    }

    /**
     * Reads the post back and checks text and photo count.
     * Returns an empty string when everything matches, otherwise a human readable warning.
     */
    fun verifyPost(token: String, groupId: Long, postId: Long, expectedText: String, expectedPhotos: Int): String {
        val json = call(token, "wall.getById", mapOf("posts" to "-${groupId}_$postId"))
        val root = json.opt("response")
        val items: JSONArray? = when (root) {
            is JSONObject -> root.optJSONArray("items")
            is JSONArray -> root
            else -> null
        }
        val item = items?.optJSONObject(0) ?: return "Пост создан, но VK пока не отдаёт запись. Проверьте позже."
        val textOk = item.optString("text").trim() == expectedText.trim()
        var photoCount = 0
        val attachments = item.optJSONArray("attachments")
        if (attachments != null) {
            for (i in 0 until attachments.length()) {
                if (attachments.getJSONObject(i).optString("type") == "photo") photoCount++
            }
        }
        if (item.optLong("owner_id") != -groupId || item.optLong("id") != postId) return "VK вернул другую запись. Проверьте ссылку."
        val photosOk = photoCount == expectedPhotos
        if (textOk && photosOk) return ""
        val problems = ArrayList<String>()
        if (!textOk) problems.add("текст отличается от отправленного")
        if (!photosOk) problems.add("фото в записи: $photoCount из $expectedPhotos")
        return "Пост создан, но проверка нашла расхождения: " + problems.joinToString(", ")
    }

    fun describeError(code: Int, message: String): String {
        val known = when (code) {
            5 -> "авторизация VK истекла — войдите заново"
            6 -> "слишком много запросов к VK, попробуйте позже"
            9 -> "VK ограничил частоту публикаций (flood control)"
            15 -> "нет доступа к публикации в это сообщество"
            100 -> "VK отклонил параметр запроса"
            214 -> "публикация на стене сообщества запрещена настройками"
            else -> null
        }
        return if (known != null) "$known (код $code)" else "Ошибка VK $code: ${message.take(140)}"
    }
}
