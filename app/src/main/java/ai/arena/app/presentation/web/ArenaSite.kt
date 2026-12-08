package ai.arena.app.presentation.web

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

/** Чат на сайте Arena AI: работает без API-ключа, нужен только вход в аккаунт. */
const val ARENA_SITE_URL = "https://arena.ai/chat"

/**
 * Открывает страницу в браузере поверх приложения (Custom Tab): вход в аккаунт Arena AI
 * выполняется в настоящем браузере, поэтому Google и почта работают без ограничений,
 * а сессия сохраняется между запусками.
 */
/**
 * Открывает ссылку в браузере, выбранном пользователем по умолчанию (Яндекс, Chrome и т.п.).
 * Custom Tabs подставляют именно его; если их не поддерживает ни один браузер — обычный ACTION_VIEW.
 */
fun openUrl(context: Context, url: String) {
    val uri = Uri.parse(url)
    val colors = CustomTabColorSchemeParams.Builder()
        .setToolbarColor(0xFF000000.toInt())
        .setNavigationBarColor(0xFF000000.toInt())
        .build()
    val customTabs = CustomTabsIntent.Builder()
        .setDefaultColorSchemeParams(colors)
        .setShowTitle(true)
        .setUrlBarHidingEnabled(true)
        .build()
    customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { customTabs.launchUrl(context, uri) }.isSuccess
    if (opened) return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        // Совсем без браузера: показываем системный выбор приложения.
        runCatching {
            context.startActivity(
                Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "Открыть ссылку")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

fun openArenaSite(context: Context) = openUrl(context, ARENA_SITE_URL)
