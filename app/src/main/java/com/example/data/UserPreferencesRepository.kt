package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.health.connect.client.records.BloodPressureRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pulsesync_prefs")

data class UserSettings(
    val requireBiometricOnLaunch: Boolean = false,
    val verifyFingerprintOnScan: Boolean = true,
    val defaultBodyPosition: Int = BloodPressureRecord.BODY_POSITION_SITTING_DOWN,
    val defaultMeasurementLocation: Int = BloodPressureRecord.MEASUREMENT_LOCATION_LEFT_UPPER_ARM,
    val lastHealthConnectSyncMillis: Long? = null,
    val disclaimerBannerDismissed: Boolean = false,
    val dailyWatchReminderEnabled: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val REQUIRE_BIOMETRIC_ON_LAUNCH = booleanPreferencesKey("require_biometric_on_launch")
        val VERIFY_FINGERPRINT_ON_SCAN = booleanPreferencesKey("verify_fingerprint_on_scan")
        val DEFAULT_BODY_POSITION = intPreferencesKey("default_body_position")
        val DEFAULT_MEASUREMENT_LOCATION = intPreferencesKey("default_measurement_location")
        val LAST_HC_SYNC_MILLIS = longPreferencesKey("last_hc_sync_millis")
        val DISCLAIMER_DISMISSED = booleanPreferencesKey("disclaimer_dismissed")
        val DAILY_WATCH_REMINDER = booleanPreferencesKey("daily_watch_reminder")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            requireBiometricOnLaunch = prefs[Keys.REQUIRE_BIOMETRIC_ON_LAUNCH] ?: false,
            verifyFingerprintOnScan = prefs[Keys.VERIFY_FINGERPRINT_ON_SCAN] ?: true,
            defaultBodyPosition = prefs[Keys.DEFAULT_BODY_POSITION]
                ?: BloodPressureRecord.BODY_POSITION_SITTING_DOWN,
            defaultMeasurementLocation = prefs[Keys.DEFAULT_MEASUREMENT_LOCATION]
                ?: BloodPressureRecord.MEASUREMENT_LOCATION_LEFT_UPPER_ARM,
            lastHealthConnectSyncMillis = prefs[Keys.LAST_HC_SYNC_MILLIS],
            disclaimerBannerDismissed = prefs[Keys.DISCLAIMER_DISMISSED] ?: false,
            dailyWatchReminderEnabled = prefs[Keys.DAILY_WATCH_REMINDER] ?: false
        )
    }

    suspend fun setRequireBiometricOnLaunch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_BIOMETRIC_ON_LAUNCH] = enabled }
    }

    suspend fun setVerifyFingerprintOnScan(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VERIFY_FINGERPRINT_ON_SCAN] = enabled }
    }

    suspend fun setDefaultBodyPosition(position: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_BODY_POSITION] = position }
    }

    suspend fun setDefaultMeasurementLocation(location: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_MEASUREMENT_LOCATION] = location }
    }

    suspend fun updateLastSyncTime(timestampMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_HC_SYNC_MILLIS] = timestampMillis }
    }

    suspend fun dismissDisclaimerBanner() {
        context.dataStore.edit { it[Keys.DISCLAIMER_DISMISSED] = true }
    }

    suspend fun setDailyWatchReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_WATCH_REMINDER] = enabled }
    }
}
