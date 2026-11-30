package com.example.data

import android.content.Context
import com.example.health.HealthConnectManager
import com.example.health.HealthConnectStatus
import com.example.notifications.ReminderHelper
import com.example.widget.PulseSyncWidgetProvider
import kotlinx.coroutines.flow.Flow

data class SaveReadingResult(
    val localId: Long,
    val syncedToHealthConnect: Boolean,
    val message: String
)

class VitalsRepository(
    private val context: Context,
    private val dao: BloodPressureDao,
    private val healthConnect: HealthConnectManager,
    private val preferences: UserPreferencesRepository
) {
    val readingsFlow: Flow<List<BloodPressureReadingEntity>> = dao.observeAllReadings()
    val settingsFlow: Flow<UserSettings> = preferences.settingsFlow

    suspend fun getHealthConnectStatus(): HealthConnectStatus = healthConnect.getStatus()

    suspend fun saveAndSyncReading(reading: BloodPressureReadingEntity): SaveReadingResult {
        val localId = dao.upsert(reading)
        val saved = reading.copy(id = localId)
        val syncResult = healthConnect.writeBloodPressureAndPulse(saved)
        val result = if (syncResult.isSuccess) {
            val hcId = syncResult.getOrNull()
            dao.markSynced(localId, hcId)
            preferences.updateLastSyncTime(System.currentTimeMillis())
            SaveReadingResult(
                localId = localId,
                syncedToHealthConnect = true,
                message = "Saved and synced to Google Health Connect"
            )
        } else {
            SaveReadingResult(
                localId = localId,
                syncedToHealthConnect = false,
                message = "Saved locally. Grant Health Connect permissions to sync."
            )
        }
        PulseSyncWidgetProvider.refreshAll(context)
        return result
    }

    suspend fun syncPendingToHealthConnect(): Result<Int> {
        val unsynced = dao.getUnsyncedReadings()
        if (unsynced.isEmpty()) return Result.success(0)

        var syncedCount = 0
        var lastError: Throwable? = null
        for (reading in unsynced) {
            val result = healthConnect.writeBloodPressureAndPulse(reading)
            if (result.isSuccess) {
                dao.markSynced(reading.id, result.getOrNull())
                syncedCount++
            } else {
                lastError = result.exceptionOrNull()
            }
        }
        if (syncedCount > 0) {
            preferences.updateLastSyncTime(System.currentTimeMillis())
            PulseSyncWidgetProvider.refreshAll(context)
        }
        return if (lastError != null && syncedCount == 0) {
            Result.failure(lastError)
        } else {
            Result.success(syncedCount)
        }
    }

    suspend fun importFromHealthConnect(daysBack: Long = 30): Result<Int> {
        val remoteResult = healthConnect.readRecentBloodPressureRecords(daysBack)
        if (remoteResult.isFailure) {
            return Result.failure(remoteResult.exceptionOrNull() ?: Exception("Import failed"))
        }

        val remoteRecords = remoteResult.getOrDefault(emptyList())
        var importedCount = 0
        for (remote in remoteRecords) {
            val existingByHc = remote.healthConnectRecordId?.let { dao.findByHealthConnectId(it) }
            val existingByClient = dao.findByClientRecordId(remote.clientRecordId)
            if (existingByHc == null && existingByClient == null) {
                dao.upsert(remote)
                importedCount++
            }
        }
        preferences.updateLastSyncTime(System.currentTimeMillis())
        if (importedCount > 0) {
            PulseSyncWidgetProvider.refreshAll(context)
        }
        return Result.success(importedCount)
    }

    fun isSamsungHealthInstalled(): Boolean = healthConnect.isSamsungHealthInstalled()

    suspend fun syncWithSamsungHealth(): Result<Pair<Int, Int>> {
        val pushed = syncPendingToHealthConnect()
        if (pushed.isFailure) {
            return Result.failure(pushed.exceptionOrNull() ?: Exception("Health Connect write failed"))
        }
        val pulled = importFromHealthConnect()
        if (pulled.isFailure) {
            return Result.failure(pulled.exceptionOrNull() ?: Exception("Health Connect read failed"))
        }
        return Result.success(pushed.getOrDefault(0) to pulled.getOrDefault(0))
    }

    suspend fun syncHeartRateOnly(bpm: Int, clientRecordId: String): Result<String?> {
        val res = healthConnect.writeHeartRateOnly(bpm = bpm, clientRecordId = clientRecordId)
        if (res.isSuccess) {
            preferences.updateLastSyncTime(System.currentTimeMillis())
        }
        return res
    }

    suspend fun deleteReading(reading: BloodPressureReadingEntity) {
        if (reading.syncedToHealthConnect) {
            healthConnect.deleteBloodPressureRecord(reading)
        }
        dao.deleteById(reading.id)
        PulseSyncWidgetProvider.refreshAll(context)
    }

    suspend fun setRequireBiometricOnLaunch(enabled: Boolean) =
        preferences.setRequireBiometricOnLaunch(enabled)

    suspend fun setVerifyFingerprintOnScan(enabled: Boolean) =
        preferences.setVerifyFingerprintOnScan(enabled)

    suspend fun setDefaultBodyPosition(position: Int) =
        preferences.setDefaultBodyPosition(position)

    suspend fun setDefaultMeasurementLocation(location: Int) =
        preferences.setDefaultMeasurementLocation(location)

    suspend fun dismissDisclaimerBanner() =
        preferences.dismissDisclaimerBanner()

    suspend fun setDailyWatchReminderEnabled(enabled: Boolean) {
        preferences.setDailyWatchReminderEnabled(enabled)
        ReminderHelper.setDailyReminder(context, enabled)
    }

    fun isGloryFitInstalled(): Boolean = ReminderHelper.isGloryFitInstalled(context)

    fun openGloryFitApp() = ReminderHelper.openGloryFitApp(context)

    fun sendWatchReminderNow(latest: BloodPressureReadingEntity?): Boolean =
        ReminderHelper.sendWatchReminderNow(context, latest)

    fun openHealthConnectSettings() = healthConnect.openHealthConnectSettings()

    fun openProviderPlayStore() = healthConnect.openProviderPlayStore()

    fun openSamsungHealth() = healthConnect.openSamsungHealth()
}
