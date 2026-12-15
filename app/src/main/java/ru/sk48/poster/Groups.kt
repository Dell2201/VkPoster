package ru.sk48.poster

import org.json.JSONArray
import org.json.JSONObject

object Groups {
    fun parse(input: String): Long? = input.takeIf { it.matches(Regex("[1-9][0-9]{0,18}")) }?.toLongOrNull()
    fun initial(legacy: Boolean, extras: String?, clientId: String?): Pair<List<Community>,String> {
        if (!legacy) return emptyList<Community>() to ""
        return decode(extras ?: "[]") to clientId.orEmpty()
    }

    fun managedName(json: JSONObject, id: Long): String? {
        val rows = json.optJSONObject("response")?.optJSONArray("groups") ?: json.optJSONArray("response") ?: return null
        val row = rows.optJSONObject(0) ?: return null
        if (row.optLong("id") != id || row.has("deactivated")) return null
        if (row.optInt("is_admin") != 1 && !row.optBoolean("is_admin")) return null
        return row.optString("name").trim().takeIf { it.isNotEmpty() }
    }

    fun encode(items: List<Community>) = JSONArray().apply {
        items.distinctBy { it.id }.forEach { g ->
            put(JSONObject().put("id",g.id).put("name",g.displayName).put("phone",g.phone)
                .put("site",g.site).put("address",g.address).put("hashtags",g.hashtags).put("about",g.about))
        }
    }.toString()

    fun decode(raw: String): List<Community> {
        val rows = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val items = mutableListOf<Community>()
        for (i in 0 until rows.length()) {
            val o = rows.optJSONObject(i) ?: continue
            val id = parse(o.optString("id")) ?: continue
            val name = o.optString("name")
            if (name.isBlank() || items.any { it.id == id }) continue
            items.add(Community(id,name,o.optString("phone"),o.optString("site"),o.optString("address"),o.optString("hashtags"),o.optString("about")))
        }
        return items
    }
}