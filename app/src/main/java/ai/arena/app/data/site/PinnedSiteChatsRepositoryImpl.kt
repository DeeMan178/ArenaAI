package ai.arena.app.data.site

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ai.arena.app.domain.model.PinnedSiteChat
import ai.arena.app.domain.repository.PinnedSiteChatsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.pinnedDataStore: DataStore<Preferences> by preferencesDataStore(name = "arena_pinned_chats")

/**
 * Закреплённые чаты сайта Arena AI.
 *
 * Почему отдельно от Room: таблица `chats` описывает чаты **своего** чата через API-ключ,
 * у них другие идентификаторы и своя история сообщений. Смешивать нельзя, поэтому
 * закреплённые чаты сайта живут отдельным списком в DataStore: миграция схемы Room не нужна,
 * а формат устойчив к изменениям — незнакомые поля просто игнорируются.
 *
 * Хранятся только url, id, название и время закрепления: ничего, что нельзя восстановить
 * с сайта, здесь нет.
 */
class PinnedSiteChatsRepositoryImpl(
    context: Context,
    private val json: Json,
) : PinnedSiteChatsRepository {

    private val dataStore = context.pinnedDataStore

    override val pinned: Flow<List<PinnedSiteChat>> = dataStore.data.map { prefs ->
        decode(prefs[KEY_PINNED])
    }

    override suspend fun toggle(chat: PinnedSiteChat) {
        dataStore.edit { prefs ->
            val current = decode(prefs[KEY_PINNED])
            val key = chat.key
            val next = if (current.any { it.key == key }) {
                current.filterNot { it.key == key }
            } else {
                // Новые закреплённые — сверху: пользователь ждёт их рядом с «Новым чатом».
                listOf(chat) + current.filterNot { it.key == key }
            }
            prefs[KEY_PINNED] = json.encodeToString(next)
        }
    }

    override suspend fun unpin(key: String) {
        dataStore.edit { prefs ->
            val current = decode(prefs[KEY_PINNED])
            val next = current.filterNot { it.key == key }
            if (next.size != current.size) prefs[KEY_PINNED] = json.encodeToString(next)
        }
    }

    /**
     * Обновляет названия закреплённых чатов по свежему списку с сайта.
     * Чаты, которых в списке не оказалось, не удаляем: сайт мог отдать неполный список
     * (пагинация, вкладка не активна) — закрепление дороже, чем устаревшее имя.
     */
    override suspend fun syncTitles(titles: Map<String, String>) {
        if (titles.isEmpty()) return
        dataStore.edit { prefs ->
            val current = decode(prefs[KEY_PINNED])
            var changed = false
            val next = current.map { chat ->
                val fresh = titles[chat.key] ?: titles[chat.keyOfQuery()] ?: chat.title
                if (fresh != chat.title) {
                    changed = true
                    chat.copy(title = fresh)
                } else {
                    chat
                }
            }
            if (changed) prefs[KEY_PINNED] = json.encodeToString(next)
        }
    }

    override suspend fun forget(keys: Set<String>) {
        if (keys.isEmpty()) return
        dataStore.edit { prefs ->
            val current = decode(prefs[KEY_PINNED])
            val next = current.filterNot { it.key in keys }
            if (next.size != current.size) prefs[KEY_PINNED] = json.encodeToString(next)
        }
    }

    private fun decode(raw: String?): List<PinnedSiteChat> = raw
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { json.decodeFromString<List<PinnedSiteChat>>(it) }.getOrNull() }
        ?: emptyList()

    /**
     * Ключ для поиска названия: сайт может отдавать ссылку с доменом, а может — только путь.
     * Приводим оба вида к пути, чтобы сопоставление не зависело от формы ссылки.
     */
    private fun PinnedSiteChat.keyOfQuery(): String = PinnedSiteChat.pathOf(url)

    private companion object {
        val KEY_PINNED = stringPreferencesKey("pinned_site_chats_json")
    }
}
