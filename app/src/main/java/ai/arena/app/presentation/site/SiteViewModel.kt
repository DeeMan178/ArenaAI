package ai.arena.app.presentation.site

import ai.arena.app.domain.model.PinnedSiteChat
import ai.arena.app.domain.repository.PinnedSiteChatsRepository
import ai.arena.app.domain.repository.SettingsRepository
import ai.arena.app.presentation.launchSafely
import ai.arena.app.presentation.web.openUrl
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import androidx.lifecycle.ViewModel
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Настройки сайта: представляться браузером, переводить на русский, оформление Gemini. */
private data class SiteOptions(
    val browserUserAgent: Boolean,
    val translate: Boolean,
    val geminiSkin: Boolean,
)

/** Чат на сайте Arena AI: название и ссылка внутри сайта. */
data class SiteChat(
    val title: String,
    val href: String,
)

data class SiteUiState(
    val url: String = SiteRoutes.CHAT,
    val chatTitle: String = "Новый чат",
    val loading: Boolean = true,
    /** Первая загрузка — показываем полноэкранную заставку, дальше только полоску прогресса. */
    val firstLoad: Boolean = true,
    val progress: Int = 0,
    val error: Boolean = false,
    val canGoBack: Boolean = false,
    /** В шапке текущей страницы есть кнопка рабочей области Arena. */
    val workspaceAvailable: Boolean = false,
    /** Список чатов с сайта (из его боковой панели) для быстрого переключения. */
    val siteChats: List<SiteChat> = emptyList(),
    /** Закреплённые чаты: локальный список приложения, сайт о нём не знает. */
    val pinnedChats: List<PinnedSiteChat> = emptyList(),
    /** Шапку сайт ещё не назвал — показываем спокойный заголовок вместо «Новый чат». */
    val chatTitleKnown: Boolean = false,
    /** Внизу страницы есть непрочитанное — показываем стрелку «вниз». */
    val canScrollDown: Boolean = false,
    /** Выше есть что смотреть — показываем стрелку «вверх». */
    val canScrollUp: Boolean = false,
    /** Google отказал во входе из встроенного браузера. */
    val googleBlocked: Boolean = false,
    val notice: String? = null,
)

/**
 * Сайт Arena AI внутри приложения: весь функционал сайта (чаты, выбор моделей, генерация картинок
 * и видео, режим агента) без API-ключа. WebView живёт в ViewModel, поэтому страница не перезагружается
 * при повороте экрана и при переходах в настройки.
 */
class SiteViewModel(
    private val settingsRepository: SettingsRepository,
    private val pinnedRepository: PinnedSiteChatsRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(SiteUiState())
    val ui: StateFlow<SiteUiState> = _ui.asStateFlow()

    /** Полноэкранное видео или превью, которое сайт открыл поверх страницы. */
    private val _customView = MutableStateFlow<View?>(null)
    val customView: StateFlow<View?> = _customView.asStateFlow()

    /** Всплывающее окно (вход через Google, ссылки в новой вкладке). */
    private val _popupView = MutableStateFlow<WebView?>(null)
    val popupView: StateFlow<WebView?> = _popupView.asStateFlow()

    /** Окно сайта не загрузилось: показываем причину и выход в браузер. */
    private val _popupError = MutableStateFlow<String?>(null)
    val popupError: StateFlow<String?> = _popupError.asStateFlow()

    /** Адрес окна: по нему открываем страницу в обычном браузере, если WebView её не тянет. */
    private val _popupUrl = MutableStateFlow("")
    val popupUrl: StateFlow<String> = _popupUrl.asStateFlow()

    private val _diagnostics = MutableStateFlow("")
    /** Текст пункта «Проверка сайта». */
    val diagnostics: StateFlow<String> = _diagnostics.asStateFlow()

    @SuppressLint("StaticFieldLeak")
    private var webView: WebView? = null
    private var defaultUserAgent: String? = null
    private var translatorScript: String? = null
    private var skinScript: String? = null
    private var chatTitleScript: String? = null
    /** Единый конфиг селекторов сайта: выполняется раньше остальных скриптов. */
    private var selectorsScript: String? = null
    /** Действия с сайтом: переименование, удаление, закрепление, «Ещё» в панели. */
    private var actionsScript: String? = null
    private var startScript: ScriptHandler? = null
    private var bridgeAttached = false
    private var androidBridge: ArenaAndroidBridge? = null
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingPermission: PermissionRequest? = null
    private val diagnosticsLog = StringBuilder()
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    /** Автоскролл к началу ответа включён в настройках приложения. */
    private var autoScrollToAnswer = true
    /** Держать экран у конца в режиме «агент»: агент пишет много и подряд. */
    private var followAgentOutput = true

    /** Опрос состояния прокрутки, пока экран сайта виден. */
    private var scrollWatcher: CoroutineScope? = null

    /** Настройки сайта; null — ещё не прочитаны. */
    private var options: SiteOptions? = null
    private var translateEnabled = true
    private var skinEnabled = true
    private var pendingLoad = false
    private var loaded = false

    /** Экран подставляет выбор файлов и запрос доступа к микрофону. */
    var onFileChooser: ((Array<String>) -> Unit)? = null
    var onMicPermission: (() -> Unit)? = null

    init {
        launchSafely {
            settingsRepository.settings
                .map { SiteOptions(it.siteBrowserUserAgent, it.siteTranslate, it.siteGeminiSkin) }
                .distinctUntilChanged()
                .collect { next ->
                    val previous = options
                    options = next
                    translateEnabled = next.translate
                    skinEnabled = next.geminiSkin
                    val view = webView ?: return@collect
                    applyUserAgent(view, next.browserUserAgent)
                    updateStartScript(view)
                    when {
                        pendingLoad -> {
                            pendingLoad = false
                            loaded = true
                            view.loadUrl(_ui.value.url)
                        }

                        loaded && previous != null && previous != next -> view.reload()
                    }
                }
        }
        observeBehavior()
        observePinned()
    }

    /**
     * Закреплённые чаты: список хранится локально, страница получает его для меню
     * «Закрепить / Открепить», а названия подтягиваются из списка чатов сайта.
     */
    private fun observePinned() {
        launchSafely {
            pinnedRepository.pinned.collect { chats ->
                _ui.update { it.copy(pinnedChats = chats) }
                pushPinnedToPage(chats)
            }
        }
    }

    /** Отдаём странице пути закреплённых: по ним подписывается пункт меню. */
    private fun pushPinnedToPage(chats: List<PinnedSiteChat>) {
        val view = webView ?: return
        // Передаём путь и название: секцию в панели сайта рисует скрипт, ему нужно имя.
        val items = JSONArray().apply {
            chats.forEach { chat ->
                put(
                    JSONObject()
                        .put("path", chat.key)
                        .put("title", chat.title.ifBlank { chat.id }),
                )
            }
        }
        view.evaluateJavascript(
            "window.__arenaSetPinned && window.__arenaSetPinned(${JSONObject.quote(items.toString())});",
            null,
        )
    }

    /** Настройки поведения страницы: автоскролл к ответу и режим «агент». */
    private fun observeBehavior() {
        launchSafely {
            // Настройка автоскролла применяется при следующей загрузке страницы.
            settingsRepository.settings
                .map { it.autoScrollToAnswer to it.followAgentOutput }
                .distinctUntilChanged()
                .collect { (toAnswer, followAgent) ->
                    autoScrollToAnswer = toAnswer
                    followAgentOutput = followAgent
                }
        }
    }

    /** Создаёт WebView один раз; повторные вызовы возвращают тот же экземпляр. */
    @SuppressLint("SetJavaScriptEnabled")
    fun webView(context: Context): WebView {
        webView?.let { return it }
        val view = WebView(context)
        val appContext = context.applicationContext
        defaultUserAgent = view.settings.userAgentString
        configure(view)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }
        view.webViewClient = siteClient(appContext)
        view.webChromeClient = siteChromeClient(appContext)
        view.setDownloadListener { url, _, contentDisposition, mimeType, _ ->
            onDownload(appContext, url, contentDisposition, mimeType)
        }
        webView = view
        val current = options
        if (current == null) {
            // Настройки ещё читаются — загрузим страницу, как только они придут.
            pendingLoad = true
        } else {
            applyUserAgent(view, current.browserUserAgent)
            updateStartScript(view)
            loaded = true
            view.loadUrl(_ui.value.url)
        }
        return view
    }

    /** Переход на чат сайта по ссылке из его боковой панели. */
    fun openSiteChat(chat: SiteChat) {
        SiteInfoParser.absoluteUrl(chat.href)?.let(::open)
    }

    /** Перемотка к началу ответа; повторные вызовы поднимают на ответ выше. */
    fun scrollToAnswerStart() {
        val view = webView ?: return
        view.evaluateJavascript(
            "window.__arenaScrollToAnswer ? String(window.__arenaScrollToAnswer()) : 'nostart'",
        ) { _ ->
            // В начале чата подъём невозможен — просто ничего не происходит, без уведомлений.
        }
    }

    /** Вниз к концу чата — как кнопка сайта: доводит до самого низа. */
    fun scrollToEnd() {
        val view = webView ?: return
        view.evaluateJavascript(
            "window.__arenaScrollToEnd ? String(window.__arenaScrollToEnd()) : 'false'",
        ) { _ ->
            // Сайт дописывает блоки после команды — пересчитываем состояние чуть позже.
            view.postDelayed({ refreshScrollState() }, 250)
            view.postDelayed({ refreshScrollState() }, 650)
        }
    }

    /**
     * Пересчитать состояние стрелок. Пока экран виден, приложение раз в секунду спрашивает
     * страницу, куда можно листать: это надёжнее JS-моста, который сайт иногда пересоздаёт.
     */
    fun refreshScrollState() {
        val view = webView ?: return
        view.evaluateJavascript(SCROLL_STATE_JS) { result ->
            val json = decodeJsString(result)
            if (json.isBlank()) return@evaluateJavascript
            runCatching {
                val state = JSONObject(json)
                setScrollState(
                    canScrollDown = state.optBoolean("down", false),
                    canScrollUp = state.optBoolean("up", false),
                )
            }
        }
    }

    /** Экран показан: включаем опрос состояния стрелок. */
    fun startScrollWatcher() {
        if (scrollWatcher != null) return
        scrollWatcher = CoroutineScope(SupervisorJob() + Dispatchers.Main).apply {
            launch {
                while (isActive) {
                    refreshScrollState()
                    delay(SCROLL_POLL_MS)
                }
            }
        }
    }

    /** Экран скрыт: опрос останавливаем, чтобы не тратить батарею. */
    fun stopScrollWatcher() {
        scrollWatcher?.cancel()
        scrollWatcher = null
    }

    // ---------- Действия экрана ----------

    fun open(url: String) {
        _ui.update { it.copy(url = url, chatTitle = defaultChatTitle(url), workspaceAvailable = false) }
        val view = webView ?: return
        if (loaded) view.loadUrl(url)
    }

    fun newChat() = open(SiteRoutes.CHAT)

    /**
     * Главное меню экрана — меню самого сайта (новый чат, история, поиск, рейтинг).
     * Кнопку сайта нажимаем из страницы; если её нет, показываем меню приложения.
     */
    fun openSiteMenu(fallback: () -> Unit) {
        val view = webView
        if (view == null) {
            fallback()
            return
        }
        view.evaluateJavascript(OPEN_SIDEBAR_JS) { result ->
            if (result?.trim('"').equals("false", ignoreCase = true)) fallback()
        }
    }

    fun reload() {
        _ui.update { it.copy(error = false, loading = true) }
        webView?.reload()
    }

    /**
     * Закрепить или открепить чат. Хранится локально: сайт закреплений не отдаёт,
     * а переставлять его DOM нельзя — при пагинации порядок ломается.
     */
    fun togglePinCurrentChat() {
        val state = _ui.value
        val chat = PinnedSiteChat.fromUrl(state.url, state.chatTitle, System.currentTimeMillis())
        if (chat == null) {
            notify("Закрепить можно только чат: откройте чат на сайте")
            return
        }
        launchSafely {
            pinnedRepository.toggle(chat)
            val nowPinned = _ui.value.pinnedChats.any { it.key == chat.key }
            notify(if (nowPinned) "Чат откреплён" else "Чат закреплён")
        }
    }

    /** Открепить чат из секции «Закреплённые». */
    fun unpin(key: String) {
        launchSafely { pinnedRepository.unpin(key) }
    }

    /** Открыть закреплённый чат по сохранённому адресу. */
    fun openPinned(url: String) = open(url)

    /**
     * Спросить у страницы название чата прямо сейчас, не дожидаясь наблюдателя.
     * Нужно при каждом переходе: сайт меняет чат без перезагрузки, и старое название
     * в шапке остаётся висеть, пока не нажмёшь «Обновить».
     */
    fun refreshChatTitle() {
        val view = webView ?: return
        view.evaluateJavascript(TITLE_NOW_JS) { raw ->
            val title = decodeJsString(raw).trim()
            if (title.isNotEmpty()) setChatTitle(title)
        }
    }

    /** Открывает штатное действие переименования активного чата на сайте Arena. */
    fun openChatRename() {
        runHeaderAction("openRename", "Не удалось открыть переименование чата Arena")
    }

    /**
     * Удаление текущего чата — штатным действием сайта. Если его не нашлось, показываем
     * пользователю, что удалить можно через меню сайта, а не молча ничего не делаем.
     */
    fun deleteCurrentChat() {
        runHeaderAction(
            "deleteChat",
            "Не удалось удалить чат: откройте меню сайта слева и удалите его там",
        )
    }

    /** Открывает штатную рабочую область Arena с файлами, если она доступна на странице. */
    fun openWorkspace() {
        runHeaderAction("openWorkspace", "Рабочая область Arena на этой странице не найдена")
    }

    fun goBack() {
        webView?.goBack()
    }

    fun onResume() {
        webView?.let { view ->
            view.onResume()
            view.resumeTimers()
        }
    }

    fun onPause() {
        webView?.let { view ->
            view.onPause()
            view.pauseTimers()
        }
        CookieManager.getInstance().flush()
    }

    fun dismissGoogleBlocked() = _ui.update { it.copy(googleBlocked = false) }

    fun consumeNotice() = _ui.update { it.copy(notice = null) }

    /** Выход из аккаунта на сайте: чистим cookies и локальные данные, открываем новый чат. */
    fun logout() {
        val view = webView
        closePopup()
        CookieManager.getInstance().removeAllCookies {
            view?.post {
                view.clearCache(true)
                view.clearHistory()
                view.clearFormData()
                WebStorage.getInstance().deleteAllData()
                view.loadUrl(SiteRoutes.CHAT)
            }
        }
        _ui.update {
            it.copy(
                url = SiteRoutes.CHAT,
                canGoBack = false,
                workspaceAvailable = false,
                notice = "Вы вышли из аккаунта на сайте",
            )
        }
    }

    fun onFilesPicked(uris: List<Uri>) {
        val callback = pendingFileCallback ?: return
        pendingFileCallback = null
        callback.onReceiveValue(uris.takeIf { it.isNotEmpty() }?.toTypedArray())
    }

    fun onFileChooserCancelled() {
        val callback = pendingFileCallback ?: return
        pendingFileCallback = null
        callback.onReceiveValue(null)
    }

    fun onMicPermissionResult(granted: Boolean) {
        val request = pendingPermission ?: return
        pendingPermission = null
        if (granted) request.grant(request.resources) else request.deny()
    }

    fun hideCustomView() {
        _customView.value = null
    }

    /** Экран убрал полноэкранное видео — сообщаем WebView, что оно закрыто. */
    fun customViewHidden() {
        val callback = customViewCallback ?: return
        customViewCallback = null
        callback.onCustomViewHidden()
    }

    fun closePopup() {
        val child = _popupView.value ?: return
        _popupView.value = null
        _popupError.value = null
        // Страница вызывает window.close() из колбэка самого окна — уничтожаем его после колбэка.
        Handler(Looper.getMainLooper()).post {
            (child.parent as? ViewGroup)?.removeView(child)
            child.stopLoading()
            child.destroy()
        }
    }

    override fun onCleared() {
        closePopup()
        startScript?.remove()
        startScript = null
        webView?.let { view ->
            view.stopLoading()
            view.removeJavascriptInterface(BRIDGE_NAME)
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
        }
        webView = null
        stopScrollWatcher()
        super.onCleared()
    }

    // ---------- Настройка WebView ----------

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(view: WebView) {
        // Фон Gemini (#131314): страница не мигает чёрным при загрузке.
        view.setBackgroundColor(0xFF131314.toInt())
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            javaScriptCanOpenWindowsAutomatically = true
            // Нужно для входа через Google: сайт открывает окно выбора аккаунта.
            setSupportMultipleWindows(true)
            mediaPlaybackRequiresUserGesture = false
            setGeolocationEnabled(false)
            // Тёмная тема сайта — как в Gemini.
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(this, true)
            }
        }
        // На новых версиях Android у встроенного браузера можно отключить заголовок X-Requested-With,
        // по которому Google узнаёт WebView и отказывает во входе. Метода нет в SDK 35 — вызываем по имени.
        runCatching {
            val mode = WebSettings::class.java.getField("REQUESTED_WITH_HEADER_MODE_OFF").getInt(null)
            WebSettings::class.java
                .getMethod("setRequestedWithHeaderMode", Int::class.javaPrimitiveType)
                .invoke(view.settings, mode)
        }
    }

    private fun applyUserAgent(view: WebView, browserMode: Boolean) {
        val original = defaultUserAgent ?: view.settings.userAgentString.also { defaultUserAgent = it }
        view.settings.userAgentString = if (browserMode) browserUserAgent(original) else original
    }

    /** User-Agent обычного мобильного Chrome: без меток «; wv» и «Version/x.y». */
    private fun browserUserAgent(original: String): String = original
        .replace("; wv", "")
        .replace(Regex("Version/\\d+\\.\\d+ "), "")

    private fun siteClient(appContext: Context) = object : WebViewClient() {

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            updateBridge(view, url)
            _ui.update {
                it.copy(
                    url = url,
                    chatTitle = defaultChatTitle(url),
                    chatTitleKnown = defaultChatTitle(url) == NO_CHAT_TITLE,
                    workspaceAvailable = false,
                    loading = true,
                    progress = 0,
                    error = false,
                )
            }
        }

        override fun onPageFinished(view: WebView, url: String) {
            _ui.update {
                it.copy(
                    url = url,
                    loading = false,
                    firstLoad = false,
                    progress = 100,
                    canGoBack = view.canGoBack(),
                )
            }
            if (isArenaHost(url)) {
                injectScripts(view)
                view.evaluateJavascript(arenaReadyJs(autoScrollToAnswer, followAgentOutput), null)
                // Сайт мог открыть чат без перезагрузки: спрашиваем название сразу,
                // не дожидаясь наблюдателя — иначе в шапке висит «Новый чат».
                refreshChatTitle()
                pushPinnedToPage(_ui.value.pinnedChats)
            }
            if (isGoogleHost(url)) checkGoogleBlock(view, url)
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme?.lowercase(Locale.ROOT)
            if (scheme == null || scheme in WEB_SCHEMES) return false
            openExternally(appContext, request.url)
            return true
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            // Отменённые загрузки (переход на другую страницу) ошибкой не считаем.
            if (request.isForMainFrame && error.errorCode in NETWORK_ERRORS) {
                _ui.update { it.copy(loading = false, error = true) }
            }
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: WebResourceResponse,
        ) {
            if (request.isForMainFrame && errorResponse.statusCode == 403 && isGoogleHost(request.url.toString())) {
                _ui.update { it.copy(googleBlocked = true) }
            }
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            val changed = _ui.value.url != url
            _ui.update {
                it.copy(
                    url = url,
                    chatTitle = if (!changed) it.chatTitle else defaultChatTitle(url),
                    chatTitleKnown = if (!changed) it.chatTitleKnown else defaultChatTitle(url).isNotBlank(),
                    workspaceAvailable = if (!changed) it.workspaceAvailable else false,
                    canGoBack = view.canGoBack(),
                )
            }
            // Переход между чатами на сайте — без перезагрузки страницы: название спрашиваем
            // у страницы сразу, иначе шапка показывает прошлый чат до ручного «Обновить».
            if (changed && isArenaHost(url)) {
                view.postDelayed({ refreshChatTitle() }, 120)
                view.postDelayed({ refreshChatTitle() }, 600)
            }
        }
    }

    private fun siteChromeClient(appContext: Context) = object : WebChromeClient() {

        override fun onReceivedTitle(view: WebView, title: String) {
            setPageTitle(title)
        }

        override fun onProgressChanged(view: WebView, newProgress: Int) {
            _ui.update { it.copy(progress = newProgress, loading = newProgress < 100) }
        }

        override fun onShowFileChooser(
            view: WebView,
            callback: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = callback
            val accept = params.acceptTypes.filter { it.contains('/') }.toTypedArray()
            val launcher = onFileChooser
            if (launcher == null) {
                pendingFileCallback = null
                callback.onReceiveValue(null)
                return true
            }
            launcher(if (accept.isEmpty()) arrayOf("*/*") else accept)
            return true
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            if (!request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                request.deny()
                return
            }
            pendingPermission?.deny()
            pendingPermission = request
            val launcher = onMicPermission
            if (launcher == null) {
                pendingPermission = null
                request.deny()
                return
            }
            launcher()
        }

        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message,
        ): Boolean {
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
            val child = WebView(view.context)
            configure(child)
            child.settings.userAgentString = view.settings.userAgentString
            // Окно сайта (скачать APK, подключить коннектор) тоже умеет скачивать файлы:
            // без этого клик по ссылке оставлял пустой чёрный экран.
            child.setDownloadListener { url, _, contentDisposition, mimeType, _ ->
                onDownload(appContext, url, contentDisposition, mimeType)
            }
            child.webViewClient = popupClient(appContext)
            child.webChromeClient = object : WebChromeClient() {
                override fun onCloseWindow(window: WebView) = closePopup()

                override fun onPermissionRequest(request: PermissionRequest) = request.deny()
            }
            transport.webView = child
            resultMsg.sendToTarget()
            closePopup()
            _popupError.value = null
            _popupUrl.value = ""
            _popupView.value = child
            return true
        }

        override fun onCloseWindow(window: WebView) = closePopup()

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            customViewCallback?.onCustomViewHidden()
            customViewCallback = callback
            _customView.value = view
        }

        override fun onHideCustomView() {
            _customView.value = null
            customViewCallback = null
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String,
            callback: GeolocationPermissions.Callback,
        ) {
            callback.invoke(origin, false, false)
        }
    }

    private fun popupClient(appContext: Context) = object : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme?.lowercase(Locale.ROOT)
            if (scheme == null || scheme in WEB_SCHEMES) return false
            openExternally(appContext, request.url)
            closePopup()
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            rememberPopupUrl(url)
            _popupError.value = null
            // Google, Apple и Microsoft не пускают вход во встроенное окно: страница либо
            // пустая, либо «браузер не поддерживается». Не ждём ошибки — предлагаем браузер.
            if (isLoginHost(url)) {
                _popupError.value =
                    "Вход в аккаунт не работает во встроенном окне. Откройте подключение в браузере."
            }
        }

        /** Сайт часто открывает about:blank и грузит содержимое внутри — запоминаем реальный адрес. */
        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            rememberPopupUrl(url)
        }

        override fun onPageFinished(view: WebView, url: String) {
            rememberPopupUrl(url)
            if (isGoogleHost(url)) checkGoogleBlock(view, url)
            // Пустая страница вместо коннектора — почти всегда отказ «браузер не поддерживается».
            view.evaluateJavascript(
                "(function(){var b=document.body;return b?((b.innerText||'').trim().length<40" +
                    "&&!document.querySelector('iframe,video,canvas')):true;})()",
            ) { empty ->
                if (empty == "true") {
                    _popupError.value =
                        "Окно открылось пустым — страница не поддерживает встроенный браузер."
                }
            }
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError,
        ) {
            if (!request.isForMainFrame) return
            _popupError.value = "Окно не загрузилось: ${error.description}"
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: WebResourceResponse,
        ) {
            if (!request.isForMainFrame) return
            if (errorResponse.statusCode == 403 && isGoogleHost(request.url.toString())) {
                _ui.update { it.copy(googleBlocked = true) }
                _popupError.value = "Google не пускает встроенный браузер — войдите в обычном браузере"
            } else {
                _popupError.value = "Окно не открылось: сервер ответил ${errorResponse.statusCode}"
            }
        }
    }

    /** Открыть окно сайта в обычном браузере: запасной путь для коннекторов. */
    fun openPopupInBrowser() {
        val url = _popupUrl.value
        if (url.isBlank()) {
            notify("Страница ещё не загрузилась")
            return
        }
        val context = webView?.context ?: return
        closePopup()
        notify("Открываю в браузере")
        runCatching { openUrl(context, url) }
    }

    private fun updateBridge(view: WebView, url: String) {
        val wanted = isArenaHost(url)
        if (wanted == bridgeAttached) return
        bridgeAttached = wanted
        if (wanted) {
            val bridge = androidBridge
                ?: ArenaAndroidBridge(
                    context = view.context.applicationContext,
                    onMessage = ::notify,
                    onDiagnostic = ::recordDiagnostic,
                    onChatTitle = ::setChatTitle,
                    onWorkspaceAvailable = ::setWorkspaceAvailable,
                    onChats = { raw -> applySiteChats(SiteInfoParser.parseChats(raw)) },
                    onTogglePin = ::onSitePinRequest,
                    onScrollState = ::setScrollState,
                ).also { androidBridge = it }
            view.addJavascriptInterface(bridge, BRIDGE_NAME)
            attachPinListener(view)
        } else {
            view.removeJavascriptInterface(BRIDGE_NAME)
        }
    }

    private fun runHeaderAction(action: String, unavailableMessage: String) {
        val view = webView
        if (view == null) {
            notify(unavailableMessage)
            return
        }
        val quotedAction = JSONObject.quote(action)
        val script = """
            (function () {
              var actions = window.__arenaNativeChatHeaderActions;
              if (!actions || typeof actions[$quotedAction] !== 'function') return false;
              return !!actions[$quotedAction]();
            })();
        """.trimIndent()
        view.evaluateJavascript(script) { result ->
            if (result?.trim() != "true") notify(unavailableMessage)
        }
    }

    private fun setScrollState(canScrollDown: Boolean, canScrollUp: Boolean) {
        _ui.update { state ->
            if (state.canScrollDown == canScrollDown && state.canScrollUp == canScrollUp) {
                state
            } else {
                state.copy(canScrollDown = canScrollDown, canScrollUp = canScrollUp)
            }
        }
    }

    /**
     * Список чатов сайта пришёл: обновляем шапку и названия закреплённых. Название текущего
     * чата ищем по адресу — это самый надёжный источник сразу после перехода между чатами.
     */
    private fun applySiteChats(chats: List<SiteChat>) {
        val here = PinnedSiteChat.pathOf(_ui.value.url)
        val fromList = chats.firstOrNull { PinnedSiteChat.pathOf(it.href) == here }?.title
        _ui.update { state ->
            state.copy(
                siteChats = chats,
                chatTitle = if (fromList.isNullOrBlank()) state.chatTitle else fromList,
                chatTitleKnown = state.chatTitleKnown || !fromList.isNullOrBlank(),
            )
        }
        // Названия закреплённых обновляем по свежему списку сайта (ключ — путь чата).
        val titles = chats.associate { PinnedSiteChat.pathOf(it.href) to it.title }
        launchSafely { pinnedRepository.syncTitles(titles) }
    }

    /** Сайт попросил закрепить/открепить чат из своего меню (пункт добавляет приложение). */
    private fun onSitePinRequest(path: String, url: String, title: String, pinnedAt: Long) {
        val chat = PinnedSiteChat.fromUrl(path.ifBlank { url }, title, pinnedAt)
        if (chat == null) {
            notify("Не удалось определить чат для закрепления")
            return
        }
        launchSafely {
            pinnedRepository.toggle(chat)
            val nowPinned = _ui.value.pinnedChats.any { it.key == chat.key }
            recordDiagnostic("pin", "сохранено: ${chat.key}, закреплён=$nowPinned")
            notify(if (nowPinned) "Чат откреплён" else "Чат закреплён")
        }
    }

    /**
     * Второй канал закрепления: событие `arena-pin` из страницы.
     *
     * Мост WebView иногда не находит метод (обновление поверх старой сборки), и тогда
     * нажатие терялось молча. Событие ловит тот же обработчик, поэтому закрепление
     * срабатывает хотя бы по одному из двух путей.
     */
    private fun attachPinListener(view: WebView) {
        runCatching {
            view.evaluateJavascript(
                "(function(){if(window.__arenaPinBridge)return;window.__arenaPinBridge=1;" +
                    "document.addEventListener('arena-pin',function(e){" +
                    "try{var d=e.detail||{};" +
                    "window.ArenaAndroid&&window.ArenaAndroid.togglePin" +
                    "(d.path||'','https://arena.ai'+(d.path||''),d.title||'',String(Date.now()));" +
                    "}catch(err){}},false);})();",
                null,
            )
        }
    }

    private fun setWorkspaceAvailable(available: Boolean) {
        _ui.update { state ->
            if (state.workspaceAvailable == available) state else state.copy(workspaceAvailable = available)
        }
    }

    private fun setChatTitle(title: String) {
        val normalized = normalizePageTitle(title)
        _ui.update { state ->
            val nextTitle = normalized.ifBlank { defaultChatTitle(state.url) }
            if (state.chatTitle == nextTitle) {
                state
            } else {
                state.copy(chatTitle = nextTitle, chatTitleKnown = normalized.isNotBlank())
            }
        }
    }

    private fun setPageTitle(title: String) {
        val normalized = normalizePageTitle(title)
        if (normalized.isBlank()) return
        _ui.update { state ->
            // Название из заголовка документа обновляем всегда, когда оно другое: раньше оно
            // «залипало» и не перезаписывало имя прошлого чата.
            if (state.chatTitle == normalized) state
            else state.copy(chatTitle = normalized, chatTitleKnown = true)
        }
    }

    /**
     * Заголовок до того, как сайт назовёт чат. Для конкретного чата (`/chat/<id>`) имя
     * неизвестно — ставим пустую строку и ждём страницу, иначе «Новый чат» залипает в шапке.
     */
    private fun defaultChatTitle(url: String): String {
        val path = SiteRoutes.pathOf(url)
        return when {
            path == "/chat" -> "Новый чат"
            path.startsWith("/chat/") -> NO_CHAT_TITLE
            else -> ""
        }
    }

    private fun normalizePageTitle(value: String): String {
        var title = value.replace(Regex("\\s+"), " ").trim()
        val brand = "Arena AI"
        if (title.equals(brand, ignoreCase = true)) return ""
        if (title.endsWith(brand, ignoreCase = true)) {
            title = title.dropLast(brand.length).trimEnd(' ', ':', '|', '-', '—', '–')
        }
        if (title.startsWith(brand, ignoreCase = true)) {
            title = title.drop(brand.length).trimStart(' ', ':', '|', '-', '—', '–')
        }
        if (title.equals("New chat", ignoreCase = true)) return "Новый чат"
        return title.take(120)
    }

    /** Открыть страницу входа в системном браузере: во встроенном окне её блокируют. */
    fun openLoginInBrowser(url: String) {
        val context = webView?.context ?: return
        openUrl(context, url)
        closePopup()
        notify("Открываю в браузере")
    }

    private fun notify(message: String) = _ui.update { it.copy(notice = message) }

    private fun recordDiagnostic(kind: String, detail: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        // Название и список чатов меняются часто — журнал «Проверки сайта» ими не засоряем.
        if (kind == "title") {
            _ui.update { it.copy(chatTitle = detail.trim().take(120)) }
            return
        }
        synchronized(diagnosticsLog) {
            if (diagnosticsLog.length > 4000) diagnosticsLog.setLength(0)
            val line = "$time $kind: ${detail.take(200)}"
            if (!diagnosticsLog.contains(line)) diagnosticsLog.append(line).append('\n')
        }
        when (kind) {
            "model" -> notify("Меню выбора модели не открылось")
            "model-empty" -> notify("Список моделей пуст: проверьте поиск в меню и «Проверку сайта»")
            "sidebar" -> notify("Меню сайта не открылось")
        }
    }

    /**
     * Сведения для пункта «Проверка сайта»: состояние WebView, журнал ошибок страницы
     * и отчёт скрипта оформления. Результат попадает в [diagnostics].
     */
    fun refreshDiagnostics() {
        val view = webView
        if (view == null) {
            _diagnostics.value = "Страница не создана."
            return
        }
        _diagnostics.value = "Собираю сведения…"
        // Селекторы спрашиваем первыми: это самый быстрый способ увидеть, что исчезло
        // после обновления вёрстки сайта.
        view.evaluateJavascript(SELECTORS_JS) { selectorsRaw ->
            val selectorsInfo = describeSelectors(decodeJsString(selectorsRaw))
            // Второй отчёт — навигация: сколько сообщений нашлось и куда можно листать.
            view.evaluateJavascript("window.__arenaScrollInfo ? window.__arenaScrollInfo() : ''") { scrollRaw ->
                val scrollInfo = decodeJsString(scrollRaw)
                view.evaluateJavascript(INFO_JS) { result ->
                    val info = decodeJsString(result)
                    _diagnostics.value = buildString {
                        append(info.ifBlank { "Скрипт оформления не ответил." })
                        if (selectorsInfo.isNotBlank()) {
                            append("\n\nСелекторы сайта: ").append(selectorsInfo)
                        }
                        if (scrollInfo.isNotBlank()) {
                            append("\n\nНавигация: ").append(scrollInfo)
                                .append("\nСтрелки: вниз=").append(_ui.value.canScrollDown)
                                .append(", вверх=").append(_ui.value.canScrollUp)
                        }
                        append("\n\nВерсия Android: ").append(Build.VERSION.RELEASE)
                        append(", WebView: ").append(webViewVersion(view))
                        append("\nАдрес: ").append(_ui.value.url)
                        val log = synchronized(diagnosticsLog) { diagnosticsLog.toString() }
                        if (log.isNotBlank()) {
                            append("\n\nЖурнал:\n").append(log.trim().lines().takeLast(12).joinToString("\n"))
                        }
                    }
                }
            }
        }
    }

    /**
     * Отчёт по конфигу селекторов простыми словами: «найдено 40 из 43, не найдены: …».
     * Пустая строка — конфиг ещё не загрузился или страница его не видит.
     */
    private fun describeSelectors(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val report = JSONObject(raw)
            val total = report.optInt("total")
            val missing = report.optJSONArray("missing")
            val lost = buildList {
                if (missing != null) {
                    for (index in 0 until missing.length()) add(missing.optString(index))
                }
            }
            if (lost.isEmpty()) "все $total точек найдены"
            else "найдено ${total - lost.size} из $total, не найдены: ${lost.joinToString(", ")}"
        }.getOrDefault("")
    }

    fun copyDiagnosticsToClipboard() {
        val context = webView?.context ?: return
        val text = _diagnostics.value.ifBlank { "Нет сведений" }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Arena AI", text))
        notify("Сведения скопированы")
    }

    private fun webViewVersion(view: WebView): String = runCatching {
        WebSettings.getDefaultUserAgent(view.context).substringAfter("Chrome/", "").substringBefore(' ')
    }.getOrDefault("неизвестно")

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            if (raw.startsWith("\"")) JSONArray("[$raw]").optString(0) else raw
        }.getOrDefault(raw)
    }

    private fun translatorSource(view: WebView): String =
        translatorScript ?: SiteTranslator.script(view.context.assets).also { translatorScript = it }

    /** Конфиг селекторов сайта (`arena_selectors.js`): при обновлении вёрстки правится только он. */
    private fun selectorsSource(view: WebView): String =
        selectorsScript ?: view.context.assets.open(SELECTORS_ASSET).bufferedReader().use { it.readText() }
            .also { selectorsScript = it }

    private fun skinSource(view: WebView): String =
        skinScript ?: SiteSkin.script(view.context.assets).also { skinScript = it }

    /** Действия с сайтом: заголовок, переименование, удаление, закрепление, «Ещё». */
    private fun actionsSource(view: WebView): String =
        actionsScript ?: view.context.assets.open(ACTIONS_ASSET).bufferedReader().use { it.readText() }
            .also { actionsScript = it }

    /** Скрипт нативной шапки: заголовок чата, доступность файлов, переименование и рабочая область. */
    private fun chatTitleSource(view: WebView): String =
        chatTitleScript ?: view.context.assets.open("arena_chat_title.js").bufferedReader().use { it.readText() }
            .also { chatTitleScript = it }

    /**
     * Скрипты, которые выполняются в самом начале загрузки страницы: оформление Gemini
     * и перевод на русский. Там, где такая возможность WebView недоступна, они выполняются
     * после загрузки страницы (см. [injectScripts]).
     */
    private fun updateStartScript(view: WebView) {
        startScript?.remove()
        startScript = null
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val parts = buildList {
            // Конфиг селекторов нужен и скину, и скрипту шапки, и мосту меню — он идёт первым.
            add(selectorsSource(view))
            if (skinEnabled) add(skinSource(view))
            if (translateEnabled) add(translatorSource(view))
        }
        if (parts.isEmpty()) return
        val source = parts.joinToString("\n")
        // Скрипты нужны только на страницах Arena AI; если правила не поддерживаются — для всех.
        startScript = runCatching {
            WebViewCompat.addDocumentStartJavaScript(view, source, ARENA_ORIGIN_RULES)
        }.recoverCatching {
            WebViewCompat.addDocumentStartJavaScript(view, source, emptySet())
        }.getOrNull()
    }

    private fun injectScripts(view: WebView) {
        // Конфиг селекторов не зависит от оформления: без него не работают шапка и меню.
        view.evaluateJavascript(selectorsSource(view), null)
        // Действия с сайтом нужны всегда: это переименование, удаление, закрепление, «Ещё».
        view.evaluateJavascript(actionsSource(view), null)
        if (skinEnabled) view.evaluateJavascript(skinSource(view), null)
        injectTranslator(view)
        view.evaluateJavascript(chatTitleSource(view), null)
    }

    private fun injectTranslator(view: WebView) {
        if (!translateEnabled) return
        view.evaluateJavascript(translatorSource(view), null)
    }

    private fun checkGoogleBlock(view: WebView, url: String) {
        if (url.contains("disallowed_useragent", ignoreCase = true)) {
            _ui.update { it.copy(googleBlocked = true) }
            return
        }
        view.evaluateJavascript(
            "(function(){var t=((document.body&&document.body.innerText)||'').toLowerCase();" +
                "return t.indexOf('not be secure')>=0||t.indexOf('disallowed_useragent')>=0;})()",
        ) { result ->
            if (result == "true") _ui.update { it.copy(googleBlocked = true) }
        }
    }

    private fun openExternally(context: Context, uri: Uri) {
        val intent = runCatching { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) }
            .getOrNull() ?: Intent(Intent.ACTION_VIEW, uri)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fallback = intent.getStringExtra("browser_fallback_url")
        runCatching { context.startActivity(intent) }.onFailure {
            if (!fallback.isNullOrBlank()) {
                openUrl(context, fallback)
            } else {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
    }

    private fun isArenaHost(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase(Locale.ROOT) ?: return false
        return host == "arena.ai" || host.endsWith(".arena.ai")
    }

    /** Страницы входа, которые запрещают встроенные браузеры. */
    /** В адресе окна держим последний настоящий http(s)-адрес, а не about:blank. */
    private fun rememberPopupUrl(url: String) {
        val start = url.substringBefore(':').lowercase(Locale.ROOT)
        if (start == "http" || start == "https") _popupUrl.value = url
    }

    private fun isLoginHost(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase(Locale.ROOT) ?: return false
        return host == "accounts.google.com" ||
            host.endsWith(".accounts.google.com") ||
            host == "accounts.youtube.com" ||
            host == "appleid.apple.com" ||
            host == "login.microsoftonline.com" ||
            host == "login.live.com"
    }

    private fun isGoogleHost(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase(Locale.ROOT) ?: return false
        return host.endsWith("google.com") ||
            host.endsWith("googleusercontent.com") ||
            host.endsWith("gstatic.com")
    }

    // ---------- Скачивание файлов ----------

    private fun onDownload(context: Context, url: String, contentDisposition: String?, mimeType: String?) {
        when {
            url.startsWith("blob:") || url.startsWith("data:") -> downloadBlob(url, mimeType)
            url.startsWith("http://") || url.startsWith("https://") ->
                downloadDirect(context, url, contentDisposition, mimeType)

            else -> openExternally(context, Uri.parse(url))
        }
    }

    private fun downloadDirect(
        context: Context,
        url: String,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        // До Android 10 для записи в общую папку нужно разрешение — проще отдать ссылку браузеру.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            openUrl(context, url)
            return
        }
        val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setMimeType(mimeType)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }
            ?.let { request.addRequestHeader("Cookie", it) }
        webView?.settings?.userAgentString?.let { request.addRequestHeader("User-Agent", it) }
        runCatching { context.getSystemService(DownloadManager::class.java).enqueue(request) }
            .onSuccess { notify("Загрузка началась: $name") }
            .onFailure { openUrl(context, url) }
    }

    /** WebView не умеет скачивать blob-ссылки: читаем файл скриптом и передаём в приложение по частям. */
    private fun downloadBlob(url: String, mimeType: String?) {
        val view = webView ?: return
        val script = BLOB_DOWNLOAD_JS
            .replace("%URL%", JSONObject.quote(url))
            .replace("%MIME%", JSONObject.quote(mimeType.orEmpty()))
        view.evaluateJavascript(script, null)
    }

    /** Мост страницы Arena AI для загрузок, диагностики и названия активного чата. */
    private class ArenaAndroidBridge(
        private val context: Context,
        private val onMessage: (String) -> Unit,
        private val onDiagnostic: (String, String) -> Unit,
        private val onChatTitle: (String) -> Unit,
        private val onWorkspaceAvailable: (Boolean) -> Unit,
        private val onChats: (String) -> Unit,
        private val onTogglePin: (String, String, String, Long) -> Unit,
        private val onScrollState: (Boolean, Boolean) -> Unit,
    ) {
        private var name = "arena-file"
        private var mime = "application/octet-stream"
        private var expected = 0
        private var next = 0
        private val buffer = ByteArrayOutputStream()

        @JavascriptInterface
        fun begin(name: String, mime: String, chunks: Int) {
            this.name = safeFileName(name, mime)
            this.mime = mime.ifBlank { "application/octet-stream" }
            expected = chunks.coerceIn(0, 8192)
            next = 0
            buffer.reset()
        }

        @JavascriptInterface
        fun chunk(index: Int, data: String) {
            if (index != next || next >= expected) {
                fail()
                return
            }
            val decoded = runCatching { Base64.decode(data, Base64.DEFAULT) }.getOrNull()
            if (decoded == null) {
                fail()
                return
            }
            next++
            buffer.write(decoded)
        }

        @JavascriptInterface
        fun finish() {
            if (next != expected) {
                fail()
                return
            }
            val bytes = buffer.toByteArray()
            reset()
            runCatching { saveDownload(context, name, mime, bytes) }
                .onSuccess { saved -> onMessage("Файл сохранён: $saved") }
                .onFailure { onMessage("Не удалось сохранить файл") }
        }

        @JavascriptInterface
        fun failed(message: String) = fail()

        /** Сообщения страницы для «Проверки сайта» (ошибки скриптов, проблемы с меню модели). */
        @JavascriptInterface
        fun report(kind: String, detail: String) {
            if (kind.isBlank()) return
            onDiagnostic(kind, detail)
        }

        /** Заголовок открытого чата для нативной верхней панели. */
        @JavascriptInterface
        fun setChatTitle(title: String) = onChatTitle(title)

        /** Показывать кнопку рабочей области только там, где её предоставляет сайт. */
        @JavascriptInterface
        fun setWorkspaceAvailable(available: Boolean) = onWorkspaceAvailable(available)

        /** Список чатов сайта: JSON длиннее лимита журнала, поэтому идёт отдельным методом. */
        @JavascriptInterface
        fun chats(json: String) {
            if (json.isBlank()) return
            onChats(json)
        }

        /**
         * Пункт «Закрепить / Открепить» в меню чата на сайте.
         *
         * Время приходит строкой: WebView передаёт числа JavaScript как double, и параметр
         * `long` в таком мосте не находится («method not found»). Строка и разбор — надёжнее.
         */
        @JavascriptInterface
        fun togglePin(path: String, url: String, title: String, pinnedAt: String) {
            // Пишем в журнал: без этого сбой закрепления неотличим от «кнопка не нажалась».
            onDiagnostic("pin", "запрос: $path «$title»")
            onTogglePin(path, url, title, pinnedAt.toLongOrNull() ?: System.currentTimeMillis())
        }

        /** Есть ли куда листать вниз и вверх: от этого зависят плавающие стрелки. */
        @JavascriptInterface
        fun setScrollState(canScrollDown: Boolean, canScrollUp: Boolean) =
            onScrollState(canScrollDown, canScrollUp)

        private fun fail() {
            reset()
            onMessage("Не удалось скачать файл. Откройте сайт в браузере")
        }

        private fun reset() {
            expected = 0
            next = 0
            buffer.reset()
        }
    }

    private companion object {
        const val BRIDGE_NAME = "ArenaAndroid"

        /** Название чата ещё не пришло от сайта: в шапке показываем «Arena AI», не «Новый чат». */
        const val NO_CHAT_TITLE = ""

        /** Единый конфиг селекторов сайта. */
        const val SELECTORS_ASSET = "arena_selectors.js"

        /** Действия с сайтом: переименование, удаление, закрепление, «Ещё» в панели. */
        const val ACTIONS_ASSET = "arena_site_actions.js"

        /** Страницы, на которых выполняются скрипты оформления и перевода. */
        val ARENA_ORIGIN_RULES = setOf("https://arena.ai", "https://*.arena.ai")

        val WEB_SCHEMES = setOf("http", "https", "blob", "data", "about", "javascript")

        /** Как часто спрашиваем страницу о состоянии прокрутки. */
        const val SCROLL_POLL_MS = 900L

        /** Состояние стрелок: страница отдаёт JSON, читаем его без JS-моста. */
        const val SCROLL_STATE_JS =
            "(function(){try{return window.__arenaScrollState?window.__arenaScrollState():'';}catch(e){return '';}})()"

        /** Коды сетевых ошибок WebView; остальные (например, отмена загрузки) не показываем. */
        val NETWORK_ERRORS = setOf(
            WebViewClient.ERROR_HOST_LOOKUP,
            WebViewClient.ERROR_CONNECT,
            WebViewClient.ERROR_TIMEOUT,
            WebViewClient.ERROR_IO,
            WebViewClient.ERROR_PROXY_AUTHENTICATION,
            WebViewClient.ERROR_AUTHENTICATION,
            WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
        )

        /**
         * Выполняется после загрузки страницы Arena AI: после перехода в другой чат сторожи
         * автоскролла начинают с чистого листа, а автоскролл включается по настройке.
         */
        fun arenaReadyJs(autoScroll: Boolean, followAgent: Boolean = true): String = """
            (function () {
              if (typeof window.__arenaResetAutoScroll === 'function') window.__arenaResetAutoScroll();
              window.__arenaAutoScroll = $autoScroll;
              window.__arenaFollowAgent = $followAgent;
              return true;
            })();
        """.trimIndent()

        /** Нажатие на кнопку меню сайта: открывает его боковую панель с историей чатов. */
        val OPEN_SIDEBAR_JS = """
            (function () {
              try {
                var find = (window.ArenaSelectors && window.ArenaSelectors.find) || function () { return null; };
                var button = find('sidebarToggle');
                if (!button) {
                  button = document.querySelector(
                    '[data-perf-target="sidebar_toggle"], button[aria-label="Open sidebar"], [data-sidebar="trigger"]'
                  );
                }
                if (!button) return false;
                button.click();
                setTimeout(function () {
                  var panel = find('sidebar') || document.querySelector('[data-sidebar="sidebar"]');
                  var box = panel && panel.getBoundingClientRect();
                  if ((!box || box.height < 120) && window.ArenaAndroid && window.ArenaAndroid.report) {
                    window.ArenaAndroid.report('sidebar', 'меню сайта не открылось');
                  }
                }, 600);
                return true;
              } catch (error) {
                return false;
              }
            })();
        """

        /**
         * Название открытого чата прямо сейчас: шапка сайта → список панели → заголовок
         * страницы. Спрашиваем при каждом переходе между чатами.
         */
        val TITLE_NOW_JS = """
            (function () {
              try {
                if (window.__arenaChatTitleNow) return window.__arenaChatTitleNow();
                return document.title || '';
              } catch (error) {
                return '';
              }
            })();
        """.trimIndent()

        /** Отчёт по конфигу селекторов: какие точки сайта нашлись, а какие исчезли после редизайна. */
        val SELECTORS_JS =
            "(function(){try{return window.__arenaSelectorsReport?window.__arenaSelectorsReport():'';}catch(e){return '';}})()"

        /** Сведения из страницы для «Проверки сайта». */
        val INFO_JS = """
            (function () {
              if (typeof window.__arenaGeminiSkinInfo === 'function') return window.__arenaGeminiSkinInfo();
              var model = document.querySelector('[data-arena-role="model"]');
              return 'Скин: нет\\n' +
                'Кнопка модели: ' + (model ? 'да' : 'не найдена') + '\\n' +
                'Экран: ' + window.innerWidth + '×' + window.innerHeight;
            })();
        """

        val BLOB_DOWNLOAD_JS = """
            (function () {
              var bridge = window.ArenaAndroid;
              if (!bridge) return;
              fetch(%URL%).then(function (response) { return response.blob(); }).then(function (blob) {
                var name = blob.name || 'arena-file';
                var type = blob.type || %MIME% || 'application/octet-stream';
                var reader = new FileReader();
                reader.onload = function () {
                  var data = String(reader.result || '');
                  var comma = data.indexOf(',');
                  var base64 = comma >= 0 ? data.slice(comma + 1) : '';
                  var size = 524288;
                  bridge.begin(name, type, Math.ceil(base64.length / size));
                  for (var offset = 0, index = 0; offset < base64.length; offset += size, index++) {
                    bridge.chunk(index, base64.slice(offset, offset + size));
                  }
                  bridge.finish();
                };
                reader.onerror = function () { bridge.failed('read'); };
                reader.readAsDataURL(blob);
              }).catch(function (error) { bridge.failed(String(error)); });
            })();
        """
    }
}

private fun safeFileName(raw: String, mime: String): String {
    val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.').take(120)
    val base = cleaned.ifBlank { "arena-file" }
    if (base.contains('.')) return base
    val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
    return "$base.$extension"
}

private fun saveDownload(context: Context, name: String, mime: String, bytes: ByteArray): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return DownloadsSaver.save(context, name, mime, bytes)
    val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    val file = File(directory, name)
    FileOutputStream(file).use { it.write(bytes) }
    return file.absolutePath
}

/** Сохранение в «Загрузки» через MediaStore (Android 10+), без запроса разрешений. */
@RequiresApi(Build.VERSION_CODES.Q)
private object DownloadsSaver {
    fun save(context: Context, name: String, mime: String, bytes: ByteArray): String {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Arena AI")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Не удалось создать файл")
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IOException("Не удалось записать файл")
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return name
    }
}
