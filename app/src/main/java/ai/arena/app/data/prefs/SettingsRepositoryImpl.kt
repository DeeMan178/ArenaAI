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
) : SettingsRepository {

    private val dataStore = context.settingsDataStore

    override val settings: Flow<AppSettings> = flow {
        clearLegacyProfileValues()
        emitAll(dataStore.data.map { prefs -> decode(prefs[KEY_SETTINGS]) })
    }

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val next = transform(decode(prefs[KEY_SETTINGS]))
            prefs[KEY_SETTINGS] = json.encodeToString(next)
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

    private fun decode(raw: String?): AppSettings = raw
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() }
        ?: AppSettings()

    private companion object {
        val KEY_SETTINGS = stringPreferencesKey("settings_json")
    }
}
