package ru.sk48.poster

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * App settings. Secrets (DeepSeek key, VK tokens) live in EncryptedSharedPreferences,
 * everything else in a plain private SharedPreferences file.
 */
class Settings(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("poster", Context.MODE_PRIVATE)

    private val secure: SharedPreferences = createSecure(appContext)

    private fun createSecure(ctx: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            ctx,
            "poster_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    // --- secrets ---

    var deepSeekKey: String
        get() = secure.getString("deepseek_key", "") ?: ""
        set(value) = secure.edit().putString("deepseek_key", value.trim()).apply()

    var vkAccessToken: String
        get() = secure.getString("vk_access", "") ?: ""
        set(value) = secure.edit().putString("vk_access", value).apply()

    var vkRefreshToken: String
        get() = secure.getString("vk_refresh", "") ?: ""
        set(value) = secure.edit().putString("vk_refresh", value).apply()

    var vkDeviceId: String
        get() = secure.getString("vk_device", "") ?: ""
        set(value) = secure.edit().putString("vk_device", value).apply()

    var vkExpiresAt: Long
        get() = secure.getLong("vk_expires_at", 0L)
        set(value) = secure.edit().putLong("vk_expires_at", value).apply()

    // --- plain settings ---

    var vkUserName: String
        get() = prefs.getString("vk_user_name", "") ?: ""
        set(value) = prefs.edit().putString("vk_user_name", value).apply()

    var vkUserId: Long
        get() = prefs.getLong("vk_user_id", 0L)
        set(value) = prefs.edit().putLong("vk_user_id", value).apply()

    init {
        if (!prefs.contains("groups_v2")) {
            val (groups, appId) = Groups.initial(prefs.all.isNotEmpty() || vkAccessToken.isNotEmpty() || deepSeekKey.isNotEmpty(),
                prefs.getString("extra_groups", null), prefs.getString("vk_client_id", null))
            prefs.edit().putString("groups_v2", Groups.encode(groups)).putString("vk_client_id", appId)
                .remove("extra_groups").apply()
        }
    }

    var communities: List<Community>
        get() = Groups.decode(prefs.getString("groups_v2", "[]").orEmpty())
        set(value) = prefs.edit().putString("groups_v2", Groups.encode(value)).apply()

    var selectedGroupId: Long
        get() = prefs.getLong("selected_group", 0L)
        set(value) = prefs.edit().putLong("selected_group", value).apply()

    var layout: String
        get() = prefs.getString("layout", "carousel") ?: "carousel"
        set(value) = prefs.edit().putString("layout", value).apply()

    var postStyle: String
        get() = prefs.getString("post_style", null).orEmpty().ifBlank { ru.sk48.poster.ai.DeepSeek.defaultStyle }
        set(value) {
            val text = value.trim()
            prefs.edit().putString("post_style", text.takeUnless { it.isBlank() || it == ru.sk48.poster.ai.DeepSeek.defaultStyle }).apply()
        }

    var effort: ru.sk48.poster.ai.Effort
        get() = ru.sk48.poster.ai.Effort.from(prefs.getString("deepseek_effort", null))
        set(value) = prefs.edit().putString("deepseek_effort", value.key).apply()

    var deepSeekModel: String
        get() = prefs.getString("deepseek_model", "deepseek-flash") ?: "deepseek-flash"
        set(value) = prefs.edit().putString("deepseek_model", value.trim().ifEmpty { "deepseek-flash" }).apply()

    var clientId: String
        get() = prefs.getString("vk_client_id", "").orEmpty()
        set(value) = prefs.edit().putString("vk_client_id", value.trim()).apply()
}

/** Application-wide Settings singleton. */
object SettingsStore {
    @Volatile
    private var instance: Settings? = null

    fun get(context: Context): Settings {
        val existing = instance
        if (existing != null) return existing
        return synchronized(this) {
            instance ?: Settings(context.applicationContext).also { instance = it }
        }
    }
}