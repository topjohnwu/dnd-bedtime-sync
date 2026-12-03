package com.topjohnwu.dndsync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.topjohnwu.dndsync.shared.PreferenceKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.syncPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dnd_sync_preferences",
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(
                context = context,
                sharedPreferencesName = "${context.packageName}_preferences",
            )
        )
    },
)

data class SyncPreferences(
    val dndSync: Boolean = PreferenceKeys.DndSync.defaultValue,
    val dndAsBedtime: Boolean = PreferenceKeys.DndAsBedtime.defaultValue,
    val bedtimeSync: Boolean = PreferenceKeys.BedtimeSync.defaultValue,
    val watchDndSync: Boolean = PreferenceKeys.WatchDndSync.defaultValue,
    val watchVibrate: Boolean = PreferenceKeys.WatchVibrate.defaultValue,
    val samsungSleepSync: Boolean = PreferenceKeys.SamsungSleepSync.defaultValue,
)

class PreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.syncPreferencesDataStore

    val preferencesFlow: Flow<SyncPreferences> = dataStore.data.map { prefs ->
        SyncPreferences(
            dndSync = prefs[PreferenceKeys.DndSync.toKey()] ?: PreferenceKeys.DndSync.defaultValue,
            dndAsBedtime = prefs[PreferenceKeys.DndAsBedtime.toKey()]
                ?: PreferenceKeys.DndAsBedtime.defaultValue,
            bedtimeSync = prefs[PreferenceKeys.BedtimeSync.toKey()]
                ?: PreferenceKeys.BedtimeSync.defaultValue,
            watchDndSync = prefs[PreferenceKeys.WatchDndSync.toKey()]
                ?: PreferenceKeys.WatchDndSync.defaultValue,
            watchVibrate = prefs[PreferenceKeys.WatchVibrate.toKey()]
                ?: PreferenceKeys.WatchVibrate.defaultValue,
            samsungSleepSync = prefs[PreferenceKeys.SamsungSleepSync.toKey()]
                ?: PreferenceKeys.SamsungSleepSync.defaultValue,
        )
    }

    suspend fun getCurrent(): SyncPreferences = preferencesFlow.first()

    suspend fun setValue(key: PreferenceKeys, value: Boolean) {
        dataStore.edit { prefs ->
            prefs[key.toKey()] = value
        }
    }

    private fun PreferenceKeys.toKey(): Preferences.Key<Boolean> = booleanPreferencesKey(key)
}
