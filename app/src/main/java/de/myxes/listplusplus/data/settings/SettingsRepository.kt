package de.myxes.listplusplus.data.settings

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

class SettingsRepository(private val store: DataStore<Preferences>) {
    private val preferences = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    /** How often each tag was chosen as a filter. */
    val tagUses: Flow<Map<String, Int>> = preferences.map { values ->
        values.asMap().mapNotNull { (key, value) ->
            if (key.name.startsWith(USES) && value is Int) key.name.removePrefix(USES) to value else null
        }.toMap()
    }.distinctUntilChanged()

    val lastBackup: Flow<LocalDate?> = preferences.map { values ->
        values[LAST_BACKUP]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }.distinctUntilChanged()

    /** The last search terms, newest first. */
    val recentSearches: Flow<List<String>> = preferences.map { it.searches() }.distinctUntilChanged()

    suspend fun recordTagUse(id: String) {
        store.edit { it[intPreferencesKey(USES + id)] = (it[intPreferencesKey(USES + id)] ?: 0) + 1 }
    }

    suspend fun recordBackup(day: LocalDate = LocalDate.now()) {
        store.edit { it[LAST_BACKUP] = day.toString() }
    }

    /** Puts [term] on top. Hits already appear while typing, so it replaces its own unfinished beginnings. */
    suspend fun recordSearch(term: String) {
        val words = term.trim().replace(Regex("\\s+"), " ")
        if (words.isEmpty()) return
        try {
            store.edit { values ->
                val others = values.searches().filterNot { words.startsWith(it, ignoreCase = true) }
                values[SEARCHES] = (listOf(words) + others).take(MAX_SEARCHES).joinToString("\n")
            }
        } catch (_: IOException) {
            // The term is just not offered again.
        }
    }

    private fun Preferences.searches() = this[SEARCHES]?.split('\n').orEmpty()

    companion object {
        private const val USES = "uses_"
        private val LAST_BACKUP = stringPreferencesKey("last")
        private val SEARCHES = stringPreferencesKey("searches")
        private const val MAX_SEARCHES = 5

        fun create(
            context: Context,
            scope: CoroutineScope,
            name: String = "settings",
            migrations: List<DataMigration<Preferences>> = emptyList()
        ) = SettingsRepository(
            PreferenceDataStoreFactory.create(
                migrations = migrations,
                scope = scope,
                produceFile = { context.preferencesDataStoreFile(name) }
            )
        )
    }
}
