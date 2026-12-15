package ru.sk48.poster.vm

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import ru.sk48.poster.Groups
import ru.sk48.poster.Community
import ru.sk48.poster.LayoutMode
import ru.sk48.poster.MAX_PHOTOS
import ru.sk48.poster.PhotoItem
import ru.sk48.poster.SettingsStore
import ru.sk48.poster.ai.DeepSeek
import ru.sk48.poster.media.ImagePrep
import ru.sk48.poster.vk.VkApi
import ru.sk48.poster.vk.VkAuth
import java.util.UUID

data class UiState(
    val community: Community? = null,
    val communities: List<Community> = emptyList(),
    val checkingGroup: Boolean = false,
    val groupError: String? = null,
    val groupDraft: Community? = null,
    val groupEditor: Boolean = false,
    val photos: List<PhotoItem> = emptyList(),
    val topic: String = "",
    val price: String = "",
    val message: String = "",
    val layout: LayoutMode = LayoutMode.CAROUSEL,
    val generating: Boolean = false,
    val publishing: Boolean = false,
    val progress: String = "",
    val error: String? = null,
    val resultUrl: String? = null,
    val resultNote: String? = null,
    val showSettings: Boolean = false,
    val deepSeekKey: String = "",
    val deepSeekModel: String = "deepseek-flash",
    val effort: ru.sk48.poster.ai.Effort = ru.sk48.poster.ai.Effort.OFF,
    val postStyle: String = DeepSeek.defaultStyle,
    val loading: Boolean = true,
    val storageError: Boolean = false,
    val clientId: String = "",
    val signedInName: String = "",
    val signedInId: Long = 0L,
    val tokenExpiresAt: Long = 0L,
    val showLogin: Boolean = false,
    val chromeLogin: Boolean = false,
    val loggingIn: Boolean = false,
    val loginError: String? = null
)

internal inline fun UiState.editDraft(edit: UiState.() -> UiState): UiState =
    if (publishing) this else edit()

class PostViewModel(application: Application) : AndroidViewModel(application) {

    private val app: Application = application
    private val settings by lazy { SettingsStore.get(app) }

    var state by mutableStateOf(UiState())
        private set

    private var pendingPkce: VkAuth.Pkce? = null
    private var pendingClientId: String = ""

    init {
        viewModelScope.launch {
            state = try { withContext(Dispatchers.IO) { initialState() } }
            catch (_: Exception) { UiState(loading = false, storageError = true) }
        }
    }

    private fun initialState(): UiState {
        val all = settings.communities
        val savedCommunity = all.firstOrNull { it.id == settings.selectedGroupId } ?: all.firstOrNull()
        return UiState(loading = false,
            community = savedCommunity,
            communities = all,
            layout = if (settings.layout == "grid") LayoutMode.GRID else LayoutMode.CAROUSEL,
            deepSeekKey = settings.deepSeekKey,
            deepSeekModel = settings.deepSeekModel,
            effort = settings.effort,
            postStyle = settings.postStyle,
            clientId = settings.clientId,
            signedInName = settings.vkUserName,
            signedInId = settings.vkUserId,
            tokenExpiresAt = settings.vkExpiresAt
        )
    }

    // ---------- composer ----------

    fun editGroup(group: Community? = null) {
        state = state.copy(groupEditor = true, groupDraft = group, groupError = null)
    }

    fun closeGroup() {
        if (!state.checkingGroup) state = state.copy(groupEditor = false, groupDraft = null, groupError = null)
    }

    fun checkGroup(input: String) {
        if (state.checkingGroup) return
        val id = Groups.parse(input)
        val error = when {
            id == null -> "Введите числовой ID без минуса, пробелов и ссылок"
            state.communities.any { it.id == id } -> "Это сообщество уже в списке"
            settings.vkAccessToken.isBlank() -> "Сначала войдите через VK ID в настройках"
            else -> null
        }
        if (id == null || error != null) { state = state.copy(groupError = error); return }
        state = state.copy(checkingGroup = true, groupError = null)
        viewModelScope.launch {
            try {
                val name = withVkToken { token -> withContext(Dispatchers.IO) { VkApi.managedName(token, id) } }
                if (name == null) state = state.copy(groupError = "Группа не найдена или VK не подтвердил права управления")
                else state = state.copy(groupDraft = Community(id,name,"","","","",""))
            } catch (e: Exception) { state = state.copy(groupError = friendlyMessage(e)) }
            finally { state = state.copy(checkingGroup = false) }
        }
    }

    fun saveGroup(group: Community, remove: Boolean = false) {
        if (state.publishing || group.id != state.groupDraft?.id || state.checkingGroup) return
        val list = state.communities.toMutableList()
        val index = list.indexOfFirst { it.id == group.id }
        if (remove) list.removeAll { it.id == group.id }
        else if (index < 0) list.add(group) else list[index] = group
        settings.communities = list
        val active = list.firstOrNull { it.id == state.community?.id } ?: list.firstOrNull()
        settings.selectedGroupId = active?.id ?: 0L
        state = state.copy(communities = list, community = active, message = if (active != state.community) "" else state.message)
        closeGroup()
    }

    fun selectCommunity(community: Community) {
        state = state.editDraft {
            settings.selectedGroupId = community.id
            if (community.id != this.community?.id) copy(community = community, message = "") else this
        }
    }

    fun selectLayout(layout: LayoutMode) {
        state = state.editDraft {
            settings.layout = if (layout == LayoutMode.GRID) "grid" else "carousel"
            copy(layout = layout)
        }
    }

    fun addPhotos(uris: List<Uri>) {
        if (state.publishing || uris.isEmpty()) return
        val room = MAX_PHOTOS - state.photos.size
        if (room <= 0) {
            state = state.copy(error = "Можно приложить не больше $MAX_PHOTOS фото")
            return
        }
        val added = uris.take(room).map { PhotoItem(id = UUID.randomUUID().toString(), uri = it) }
        val overflow = uris.size > room
        state = state.copy(
            photos = state.photos + added,
            error = if (overflow) "Можно приложить не больше $MAX_PHOTOS фото — лишние не добавлены" else state.error
        )
    }

    fun removePhoto(id: String) {
        state = state.editDraft { copy(photos = photos.filterNot { it.id == id }) }
    }

    fun clearPhotos() {
        state = state.editDraft { copy(photos = emptyList()) }
    }

    fun setTopic(value: String) {
        state = state.editDraft { copy(topic = value) }
    }

    fun setPrice(value: String) {
        state = state.editDraft { copy(price = value) }
    }

    fun setMessage(value: String) {
        state = state.editDraft { copy(message = value) }
    }

    // ---------- DeepSeek ----------

    fun generateText() {
        if (state.publishing || state.generating) return
        val topic = state.topic.trim()
        val draft = state
        val target = draft.community ?: return openSettings()
        if (topic.isEmpty() && draft.photos.isEmpty()) {
            state = state.copy(error = "Выберите фото или укажите тему для поста без фото")
            return
        }
        if (state.deepSeekKey.isBlank()) {
            state = state.copy(showSettings = true)
            return
        }
        state = state.copy(generating = true, error = null)
        viewModelScope.launch {
            try {
                val images = withContext(Dispatchers.IO) {
                    draft.photos.mapIndexed { index, item ->
                        val file = ImagePrep.prepare(app, item.uri, index, forAI = true)
                        try { file.readBytes() } finally { file.delete() }
                    }
                }
                val text = DeepSeek.generate(
                    apiKey = draft.deepSeekKey,
                    model = draft.deepSeekModel,
                    effort = draft.effort,
                    style = draft.postStyle,
                    community = target,
                    topic = topic,
                    price = draft.price,
                    images = images
                )
                if (state.photos != draft.photos || state.price != draft.price || state.topic != draft.topic || state.message != draft.message) {
                    state = state.copy(generating = false, error = "Данные изменились. Создайте текст заново.")
                    return@launch
                }
                state = state.copy(generating = false, message = text)
            } catch (e: Exception) {
                state = state.copy(generating = false, error = friendlyMessage(e))
            }
        }
    }

    // ---------- VK publishing ----------

    fun publish() {
        if (state.publishing || state.generating) return
        val text = state.message.trim()
        val photos = state.photos
        if (text.isBlank() || !DeepSeek.priceMatches(text, state.price)) {
            state = state.copy(error = if (state.price.isBlank()) "Уберите упоминание стоимости или заполните цену" else "Включите указанную цену в текст без изменений")
            return
        }
        if (settings.vkAccessToken.isBlank()) {
            state = state.copy(showLogin = true)
            return
        }
        val community = state.community ?: return openSettings()
        val layout = state.layout
        state = state.copy(
            publishing = true,
            progress = "Подключаемся к VK…",
            error = null,
            resultUrl = null,
            resultNote = null
        )
        viewModelScope.launch {
            try {
                val admin = withVkToken { token -> withContext(Dispatchers.IO) { VkApi.isAdmin(token, community.id) } }
                if (!admin) throw VkApi.VkException("VK не подтвердил права управления сообществом")
                val attachments = ArrayList<String>()
                val total = photos.size
                photos.forEachIndexed { index, item ->
                    state = state.copy(progress = "Готовим фото ${index + 1} из $total…")
                    val file = withContext(Dispatchers.IO) { ImagePrep.prepare(app, item.uri, index) }
                    state = state.copy(progress = "Загружаем фото ${index + 1} из $total…")
                    val attachment = withVkToken { token ->
                        withContext(Dispatchers.IO) { VkApi.uploadPhoto(token, community.id, file) }
                    }
                    attachments.add(attachment)
                    file.delete()
                }

                state = state.copy(progress = "Публикуем пост…")
                val postId = withVkToken { token ->
                    withContext(Dispatchers.IO) {
                        VkApi.postWall(token, community.id, text, attachments, layout)
                    }
                }
                val url = "https://vk.com/wall-${community.id}_$postId"
                state = state.copy(progress = "Проверяем запись…")

                val warning = try {
                    withVkToken { token ->
                        withContext(Dispatchers.IO) {
                            VkApi.verifyPost(token, community.id, postId, text, attachments.size)
                        }
                    }
                } catch (e: Exception) {
                    "VK вернул ID, но проверить запись не удалось. Откройте ссылку перед повторной отправкой."
                }
                state = state.copy(
                    publishing = false,
                    progress = "",
                    resultUrl = url,
                    resultNote = warning.ifBlank { null }
                )
            } catch (e: Exception) {
                state = state.copy(publishing = false, progress = "", error = friendlyMessage(e))
            }
        }
    }

    private suspend fun <T> withVkToken(block: suspend (String) -> T): T {
        val token = freshToken(force = false)
        return try {
            block(token)
        } catch (e: VkApi.VkException) {
            if (e.code == 5) {
                val refreshed = freshToken(force = true)
                block(refreshed)
            } else {
                throw e
            }
        }
    }

    private suspend fun freshToken(force: Boolean): String {
        val access = settings.vkAccessToken
        val refresh = settings.vkRefreshToken
        val deviceId = settings.vkDeviceId
        val expiresAt = settings.vkExpiresAt
        val expiringSoon = expiresAt > 0L && System.currentTimeMillis() > expiresAt - 120_000L

        if (!force && access.isNotEmpty() && !expiringSoon) return access
        if (refresh.isEmpty() || deviceId.isEmpty()) {
            if (access.isNotEmpty() && !force) return access
            throw VkApi.VkException("Сессия VK истекла — войдите через VK ID заново", 5)
        }
        val pair = try {
            VkAuth.refresh(
                clientId = settings.clientId,
                deviceId = deviceId,
                refreshToken = refresh
            )
        } catch (e: Exception) {
            throw VkApi.VkException(
                "Не удалось обновить токен VK (${friendlyMessage(e)}). Войдите заново.",
                5
            )
        }
        saveTokenPair(pair, deviceId)
        return pair.accessToken
    }

    private fun saveTokenPair(pair: VkAuth.TokenPair, fallbackDeviceId: String) {
        settings.vkAccessToken = pair.accessToken
        if (pair.refreshToken.isNotBlank()) settings.vkRefreshToken = pair.refreshToken
        settings.vkDeviceId = pair.deviceId.ifBlank { fallbackDeviceId }
        settings.vkExpiresAt = System.currentTimeMillis() + pair.expiresIn * 1000L
        state = state.copy(tokenExpiresAt = settings.vkExpiresAt)
    }

    // ---------- VK ID login ----------

    fun openLogin() {
        if (Groups.parse(state.clientId) == null) return openSettings()
        saveSettings()
        state = state.copy(showLogin = true, loginError = null)
    }

    fun dismissLogin() {
        if (state.loggingIn) return
        pendingPkce = null
        state = state.copy(showLogin = false, chromeLogin = false, loginError = null)
    }

    private var chromeStarted = 0L
    fun openChrome(context: android.content.Context) {
        if (state.loggingIn) return
        if (Groups.parse(state.clientId) == null) return
        val url = startLogin()
        chromeStarted = android.os.SystemClock.elapsedRealtime()
        state = state.copy(chromeLogin = true, loginError = null)
        try {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.android.chrome"))
        } catch (_: android.content.ActivityNotFoundException) {
            pendingPkce = null
            state = state.copy(loginError = "Не удалось запустить Google Chrome.")
        }
    }

    fun receiveChrome(value: String) {
        if (!state.showLogin || !state.chromeLogin || state.loggingIn) return
        if (android.os.SystemClock.elapsedRealtime() - chromeStarted !in 0L..600000L) {
            pendingPkce = null
            state = state.copy(loginError = "Время входа истекло. Откройте Chrome заново кнопкой ниже.")
            return
        }
        if (!VkAuth.isCallback(Uri.parse(value))) {
            state = state.copy(loginError = "Это не итоговая страница VK. Дождитесь перехода на oauth.vk.com/blank.html. Не отправляйте ссылку в чат.")
            return
        }
        completeLogin(value) {}
    }

    /** Builds the authorize URL and remembers the PKCE pair until the redirect comes back. */
    fun startLogin(): String {
        val clientId = state.clientId
        val pkce = VkAuth.makePkce()
        pendingPkce = pkce
        pendingClientId = clientId
        return VkAuth.authorizeUrl(clientId, pkce)
    }

    fun completeLogin(redirectUrl: String, onDone: () -> Unit) {
        if (state.loggingIn) return
        val redirect = VkAuth.parseRedirect(redirectUrl)
        val pkce = pendingPkce
        if (redirect == null || pkce == null) {
            state = state.copy(loginError = "VK не вернул код авторизации — закройте окно и попробуйте снова")
            return
        }
        if (redirect.state != pkce.state) {
            state = state.copy(loginError = "Проверка state не прошла — закройте окно и попробуйте снова")
            return
        }
        pendingPkce = null
        val clientId = pendingClientId
        state = state.copy(loggingIn = true, loginError = null)
        viewModelScope.launch {
            try {
                val pair = VkAuth.exchangeCode(
                    clientId = clientId,
                    redirectUri = VkAuth.REDIRECT,
                    code = redirect.code,
                    deviceId = redirect.deviceId,
                    verifier = pkce.verifier,
                    state = pkce.state
                )
                val (id, name) = withContext(Dispatchers.IO) { VkApi.usersGet(pair.accessToken) }
                settings.vkAccessToken = pair.accessToken
                settings.vkRefreshToken = pair.refreshToken
                settings.vkDeviceId = pair.deviceId.ifBlank { redirect.deviceId }
                settings.vkExpiresAt = System.currentTimeMillis() + pair.expiresIn * 1000L
                settings.vkUserId = id
                settings.vkUserName = name
                state = state.copy(
                    loggingIn = false,
                    showLogin = false,
                    chromeLogin = false,
                    signedInId = id,
                    signedInName = name,
                    tokenExpiresAt = settings.vkExpiresAt,
                    loginError = null
                )
                onDone()
            } catch (e: Exception) {
                state = state.copy(loggingIn = false, loginError = friendlyMessage(e))
            }
        }
    }

    fun logout() {
        settings.vkAccessToken = ""
        settings.vkRefreshToken = ""
        settings.vkDeviceId = ""
        settings.vkExpiresAt = 0L
        settings.vkUserName = ""
        settings.vkUserId = 0L
        state = state.copy(signedInName = "", signedInId = 0L, tokenExpiresAt = 0L)
    }

    // ---------- settings ----------

    fun openSettings() {
        state = state.copy(showSettings = true)
    }

    fun closeSettings() {
        saveSettings()
        state = state.copy(showSettings = false, effort = settings.effort, postStyle = settings.postStyle)
    }

    fun setPostStyle(value: String) { state = state.copy(postStyle = value) }
    fun resetStyle() { setPostStyle(DeepSeek.defaultStyle) }

    fun setDeepSeekKey(value: String) {
        state = state.copy(deepSeekKey = value)
    }

    fun setEffort(value: ru.sk48.poster.ai.Effort) { state = state.copy(effort = value) }

    fun setDeepSeekModel(value: String) {
        state = state.copy(deepSeekModel = value)
    }

    fun setClientId(value: String) {
        if (state.signedInName.isBlank()) state = state.copy(clientId = value.trim())
    }

    fun saveSettings() {
        settings.deepSeekKey = state.deepSeekKey
        settings.deepSeekModel = state.deepSeekModel
        settings.effort = state.effort
        settings.postStyle = state.postStyle
        if (state.clientId.isBlank() || Groups.parse(state.clientId) != null) settings.clientId = state.clientId
    }

    // ---------- dialogs ----------

    fun clearError() {
        state = state.copy(error = null)
    }

    fun finishPost() {
        if (state.publishing) return
        state = state.copy(
            resultUrl = null,
            resultNote = null,
            message = "",
            photos = emptyList(),
            topic = "",
            price = ""
        )
    }

    private fun friendlyMessage(e: Exception): String {
        val text = e.message?.trim().orEmpty()
        return if (text.isNotEmpty()) text else "Ошибка: ${e.javaClass.simpleName}"
    }
}