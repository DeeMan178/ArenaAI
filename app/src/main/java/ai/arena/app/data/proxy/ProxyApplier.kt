package ai.arena.app.data.proxy

import ai.arena.app.domain.model.ProxyScheme
import ai.arena.app.domain.model.ProxySettings
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import kotlin.coroutines.resume

/**
 * Прокси для встроенного браузера. Android разрешает приложению задать прокси только для
 * своих WebView (androidx.webkit ProxyController) — глобальные настройки системы недоступны
 * без прав device owner, поэтому прокси действует на сайт Arena AI и превью внутри приложения,
 * а остальные приложения телефона не затрагивает.
 */
object ProxyApplier {

    /** Поддерживает ли WebView переопределение прокси. */
    fun isSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    /**
     * Применяет настройки прокси ко всем WebView приложения. Возвращает true, если прокси
     * включён и применён. Вызывать до загрузки страницы: изменения асинхронные.
     */
    suspend fun apply(proxy: ProxySettings): Boolean {
        if (!isSupported()) return false
        val server = proxy.selected()
        if (!proxy.enabled || server == null || !server.isValid()) {
            clear()
            return false
        }
        // ProxyConfig знает схемы HTTP, HTTPS и SOCKS: для SOCKS5 пишем «socks://».
        val rule = if (server.scheme == ProxyScheme.SOCKS5) {
            "socks://${server.host}:${server.port}"
        } else {
            server.url
        }
        val config = runCatching {
            ProxyConfig.Builder().addProxyRule(rule).build()
        }.getOrNull() ?: return false
        applyConfig {
            // Слушатель подтверждает, что новые соединения пойдут через прокси.
            ProxyController.getInstance().setProxyOverride(config, it.executor, it.listener)
        }
        return true
    }

    suspend fun clear() {
        if (!isSupported()) return
        applyConfig {
            ProxyController.getInstance().clearProxyOverride(it.executor, it.listener)
        }
    }

    /** Ждём подтверждения применения, но не бесконечно: интерфейс не должен зависать. */
    private suspend fun applyConfig(action: (Callback) -> Unit) {
        val callback = Callback()
        withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                callback.onApplied = {
                    if (continuation.isActive) continuation.resume(Unit)
                }
                runCatching { action(callback) }.onFailure {
                    if (continuation.isActive) continuation.resume(Unit)
                }
            }
        }
    }

    private class Callback {
        var onApplied: (() -> Unit)? = null
        val executor = Executor { command -> command.run() }
        val listener = Runnable { onApplied?.invoke() }
    }

    private const val TIMEOUT_MS = 3_000L
}
