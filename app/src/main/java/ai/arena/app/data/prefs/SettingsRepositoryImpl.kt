package ai.arena.app.data.prefs

import ai.arena.app.data.security.SecureKeyStore
import ai.arena.app.domain.model.AppSettings
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.repository.SettingsRepository
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "arena_settings")

/**
 * Настройки хранятся одним JSON-объектом в DataStore (атомарное обновление),
 * API-ключи — отдельно, в зашифрованном хранилище.
 */
class SettingsRepositoryImpl(
    context: Context,
    private val secureKeyStore: SecureKeyStore,
    private val json: Json,
    /** Мьютекс: два экрана не должны перезаписывать настройки друг друга. */
    private val writeLock: Mutex = Mutex(),
) : SettingsRepository {

    private val dataStore = context.settingsDataStore

    override val settings: Flow<AppSettings> = flow {
        clearLegacyProfileValues()
        emitAll(dataStore.data.map { prefs -> decode(prefs[KEY_SETTINGS]) })
    }

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        writeLock.withLock {
            dataStore.edit { prefs ->
                val next = transform(decode(prefs[KEY_SETTINGS]))
                prefs[KEY_SETTINGS] = json.encodeToString(next)
            }
        }
    }

    // Keystore и SharedPreferences — не на главном потоке.
    override suspend fun apiKey(type: ProviderType): String =
        withContext(Dispatchers.IO) { secureKeyStore.get(type.name).orEmpty() }

    override suspend fun setApiKey(type: ProviderType, key: String) =
        withContext(Dispatchers.IO) { secureKeyStore.put(type.name, key) }

    private suspend fun clearLegacyProfileValues() {
        dataStore.edit { prefs ->
            val raw = prefs[KEY_SETTINGS] ?: return@edit
            val cleaned = removeLegacyProfileValuesFromJson(raw, json)
            if (cleaned != raw) prefs[KEY_SETTINGS] = cleaned
        }
    }

    private fun decode(raw: String?): AppSettings {
        val text = raw?.takeIf { it.isNotBlank() } ?: return AppSettings()
        runCatching { json.decodeFromString<AppSettings>(text) }.getOrNull()?.let { return it }
        // Старые настройки могут не знать нового поля (например, режима работы). Если из-за
        // этого разбор не удался, поле подставляется значением по умолчанию — так ключи
        // провайдеров и параметры генерации пользователя не теряются.
        return runCatching {
            val patched = withDefaultWorkMode(text)
            json.decodeFromString<AppSettings>(patched)
        }.getOrNull() ?: AppSettings()
    }

    /** Подставляет `workMode` в сохранённый JSON, если его там нет. */
    private fun withDefaultWorkMode(raw: String): String {
        if (raw.contains("\"workMode\"")) return raw
        val marker = "\"showApiSections\""
        val fallback = "\"workMode\":\"SITE\""
        return if (raw.contains(marker)) {
            raw.replaceFirst(marker, fallback + "," + marker)
        } else {
            raw.trimEnd().let { text ->
                if (text.endsWith("}")) text.dropLast(1).trimEnd(' ', ',') + ",\"" + "workMode\":\"SITE\"}"
                else text
            }
        }
    }

    private companion object {
        val KEY_SETTINGS = stringPreferencesKey("settings_json")
    }
}
