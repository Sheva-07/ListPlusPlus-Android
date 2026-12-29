package de.myxes.listplusplus.testing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException

/** Keeps the settings in memory. */
class MemoryPreferences : DataStore<Preferences> {
    var fail = false
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
        if (fail) throw IOException("No space left")
        return transform(data.value).also { data.value = it }
    }
}
