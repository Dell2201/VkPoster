package ru.sk48.poster.vk

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import ru.sk48.poster.Http
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * VK ID authorization without SDK: Authorization Code + PKCE.
 * Web client, matching the desktop PKCE flow.
 */
object VkAuth {

    const val AUTH_ENDPOINT = "https://id.vk.com/authorize" // id.vk.ru is an alias
    const val TOKEN_ENDPOINT = "https://id.vk.com/oauth2/auth"
    const val SCOPE = "wall photos groups"


    data class Pkce(val verifier: String, val challenge: String, val state: String)

    data class TokenPair(
        val accessToken: String,
        val refreshToken: String,
        val deviceId: String,
        val expiresIn: Long,
        val userId: Long
    )

    data class Redirect(val code: String, val deviceId: String, val state: String)

    const val REDIRECT = "https://oauth.vk.com/blank.html"
    private val target = Uri.parse(REDIRECT)
    fun isCallback(uri: Uri) = uri.scheme == "https" && uri.encodedAuthority == target.encodedAuthority && uri.encodedPath == target.encodedPath

    private fun randomUrlSafe(length: Int): String {
        val bytes = ByteArray(length)
        SecureRandom().nextBytes(bytes)
        val encoded = Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        return encoded.take(length)
    }

    fun makePkce(): Pkce {
        val verifier = randomUrlSafe(64)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(
            digest,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        return Pkce(verifier = verifier, challenge = challenge, state = randomUrlSafe(40))
    }

    fun authorizeUrl(clientId: String, pkce: Pkce): String {
        val uri = Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", REDIRECT)
            .appendQueryParameter("scope", SCOPE)
            .appendQueryParameter("state", pkce.state)
            .appendQueryParameter("code_challenge", pkce.challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("lang_id", "0")
            .build()
        return uri.toString()
    }

    fun parseRedirect(url: String): Redirect? {
        val uri = Uri.parse(url)
        if (!isCallback(uri)) return null
        val fragment = target.buildUpon().encodedQuery(uri.encodedFragment).build()
        fun param(name: String) = (uri.getQueryParameters(name) + fragment.getQueryParameters(name)).singleOrNull()
        if (uri.getQueryParameter("error") != null || fragment.getQueryParameter("error") != null) return null
        val code = param("code")
        val deviceId = param("device_id")
        if (code.isNullOrBlank() || deviceId.isNullOrBlank()) return null
        return Redirect(code = code, deviceId = deviceId, state = param("state").orEmpty())
    }

    suspend fun exchangeCode(
        clientId: String,
        redirectUri: String,
        code: String,
        deviceId: String,
        verifier: String,
        state: String
    ): TokenPair = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId)
            .add("code", code)
            .add("device_id", deviceId)
            .add("code_verifier", verifier)
            .add("redirect_uri", redirectUri)
            .add("state", state)
            .build()
        tokenRequest(form)
    }

    suspend fun refresh(clientId: String, deviceId: String, refreshToken: String): TokenPair =
        withContext(Dispatchers.IO) {
            val form = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .add("client_id", clientId)
                .add("device_id", deviceId)
                .add("state", "poster-android")
                .build()
            tokenRequest(form)
        }

    private fun tokenRequest(form: FormBody): TokenPair {
        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(form)
            .header("Accept", "application/json")
            .build()
        return Http.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (e: Exception) {
                throw IOException("VK ID вернул неожиданный ответ (HTTP ${response.code})")
            }
            val error = json.optString("error")
            if (error.isNotEmpty()) {
                throw IOException(describeError(error, json.optString("error_description")))
            }
            val expected = (0 until form.size).first { form.name(it) == "state" }
            if (json.has("state") && json.optString("state") != form.value(expected)) throw IOException("VK ID: неверный state")
            if (json.has("scope") && !json.optString("scope").replace(',', ' ').split(' ').containsAll(SCOPE.split(' '))) throw IOException("VK ID не выдал права wall, photos и groups")
            val accessToken = json.optString("access_token")
            val refreshToken = json.optString("refresh_token") // refresh may omit it: keep old then
            if (accessToken.isEmpty()) {
                throw IOException("VK ID не вернул access_token (HTTP ${response.code})")
            }
            TokenPair(
                accessToken = accessToken,
                refreshToken = refreshToken,
                deviceId = json.optString("device_id"),
                expiresIn = json.optLong("expires_in", 3600L).let { if (it <= 0) 3600L else it },
                userId = json.optLong("user_id", 0L)
            )
        }
    }

    private fun describeError(error: String, description: String): String {
        val known = when (error) {
            "invalid_grant" -> "Код авторизации устарел или уже использован — войдите заново"
            "invalid_request" -> "VK ID отклонил запрос входа"
            "invalid_client" -> "VK ID не принял client_id — проверьте ID приложения в настройках"
            "access_denied" -> "Доступ запрещён"
            else -> "Ошибка VK ID: $error"
        }
        return if (description.isBlank()) known else "$known (${description.take(120)})"
    }
}