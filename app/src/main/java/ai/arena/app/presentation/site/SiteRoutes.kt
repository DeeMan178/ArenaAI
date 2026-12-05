package ai.arena.app.presentation.site

/** Разделы сайта Arena AI, которые открываются внутри приложения. */
object SiteRoutes {
    const val CHAT = "https://arena.ai/chat"
    const val AGENT = "https://arena.ai/agent"
    const val IMAGE = "https://arena.ai/image"
    const val VIDEO = "https://arena.ai/video"
    const val CODE = "https://arena.ai/code"
    const val SEARCH = "https://arena.ai/search"
    const val LEADERBOARD = "https://arena.ai/leaderboard"

    /** Короткие названия разделов для меню и переключателя режимов. */
    val modes: List<Pair<String, String>> = listOf(
        "Чат" to CHAT,
        "Агент" to AGENT,
        "Картинки" to IMAGE,
        "Видео" to VIDEO,
        "Код" to CODE,
        "Поиск" to SEARCH,
        "Рейтинг" to LEADERBOARD,
    )

    /** Путь раздела без домена: по нему подсвечивается выбранный режим. */
    fun pathOf(url: String): String = url.substringAfter("arena.ai", "").substringBefore('?').ifBlank { "/" }
}
