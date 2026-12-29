package de.myxes.listplusplus.data.legacy

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences

/** Takes over the SharedPreferences of versions before 2.0 into the settings. */
fun legacySettings(context: Context): List<DataMigration<Preferences>> =
    listOf("tag_choices", "backups").map { SharedPreferencesMigration(context, it) }
