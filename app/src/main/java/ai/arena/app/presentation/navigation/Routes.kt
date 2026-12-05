package ai.arena.app.presentation.navigation

object Routes {
    /** Главный экран: сайт Arena AI внутри приложения. */
    const val SITE = "site"
    const val CHAT = "chat"
    const val NOTEBOOKS = "notebooks"
    const val NOTEBOOK_DETAIL = "notebook/{id}"
    const val LIBRARY = "library"
    const val SCHEDULED = "scheduled"
    const val SETTINGS = "settings"
    const val MEDIA = "media"
    const val LIVE = "live"

    fun notebookDetail(id: String) = "notebook/$id"
}
