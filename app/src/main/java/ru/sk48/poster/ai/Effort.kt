package ru.sk48.poster.ai

import org.json.JSONObject

enum class Effort(val key: String, val title: String, private val budget: Int) {
    OFF("none", "Выключено", 1200),
    LOW("low", "Низкий", 4096),
    HIGH("high", "Высокий", 8192),
    MAX("max", "Максимальный", 16384);

    fun options() = JSONObject().apply {
        put("thinking", JSONObject().put("type", if (this@Effort == OFF) "disabled" else "enabled"))
        if (this@Effort == OFF) put("temperature", 0.7) else put("reasoning_effort", key)
        put("max_tokens", budget)
    }

    companion object {
        fun from(raw: String?) = entries.firstOrNull { it.key == raw } ?: OFF
    }
}
