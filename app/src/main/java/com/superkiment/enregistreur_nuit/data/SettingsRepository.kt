package com.kiment.nightrecorder.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(
    val autoStopHour: Int,
    val autoStopMinute: Int,
    val retentionDays: Int,
    val marginDb: Double,
) {
    companion object {
        val DEFAULT = Settings(
            autoStopHour = 9,
            autoStopMinute = 0,
            retentionDays = 7,
            marginDb = 12.0,
        )
    }
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val AUTO_STOP_HOUR = intPreferencesKey("auto_stop_hour")
        val AUTO_STOP_MINUTE = intPreferencesKey("auto_stop_minute")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val MARGIN_DB = doublePreferencesKey("margin_db")
        val DISCLOSURE_ACCEPTED = booleanPreferencesKey("disclosure_accepted")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val RECLASSIFIED_2_1 = booleanPreferencesKey("reclassified_2_1")
    }

    /** Reclassement one-shot 2.1 (clips « autre » → 7 classes) déjà effectué. */
    val reclassified21: Flow<Boolean> = context.dataStore.data.map { p ->
        p[Keys.RECLASSIFIED_2_1] ?: false
    }

    suspend fun setReclassified21() {
        context.dataStore.edit { it[Keys.RECLASSIFIED_2_1] = true }
    }

    /** Divulgation micro acceptée au premier lancement (exigence policy Play). */
    val disclosureAccepted: Flow<Boolean> = context.dataStore.data.map { p ->
        p[Keys.DISCLOSURE_ACCEPTED] ?: false
    }

    suspend fun setDisclosureAccepted() {
        context.dataStore.edit { it[Keys.DISCLOSURE_ACCEPTED] = true }
    }

    /** Onboarding vu (ou passé) au premier lancement. */
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { p ->
        p[Keys.ONBOARDING_DONE] ?: false
    }

    suspend fun setOnboardingDone() {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            autoStopHour = p[Keys.AUTO_STOP_HOUR] ?: Settings.DEFAULT.autoStopHour,
            autoStopMinute = p[Keys.AUTO_STOP_MINUTE] ?: Settings.DEFAULT.autoStopMinute,
            retentionDays = p[Keys.RETENTION_DAYS] ?: Settings.DEFAULT.retentionDays,
            marginDb = p[Keys.MARGIN_DB] ?: Settings.DEFAULT.marginDb,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setAutoStop(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.AUTO_STOP_HOUR] = hour
            it[Keys.AUTO_STOP_MINUTE] = minute
        }
    }

    suspend fun setRetentionDays(days: Int) {
        context.dataStore.edit { it[Keys.RETENTION_DAYS] = days }
    }

    suspend fun setMarginDb(margin: Double) {
        context.dataStore.edit { it[Keys.MARGIN_DB] = margin }
    }
}
