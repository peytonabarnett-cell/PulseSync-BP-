package com.example.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Pressure
import com.example.data.BloodPressureReadingEntity
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectStatus(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val grantedPermissions: Set<String> = emptySet(),
    val requiredPermissions: Set<String> = HealthConnectManager.REQUIRED_PERMISSIONS
) {
    val allPermissionsGranted: Boolean
        get() = grantedPermissions.containsAll(requiredPermissions)

    val canReadBloodPressure: Boolean
        get() = grantedPermissions.contains(HealthPermission.getReadPermission(BloodPressureRecord::class))

    val canWriteBloodPressure: Boolean
        get() = grantedPermissions.contains(HealthPermission.getWritePermission(BloodPressureRecord::class))

    val canReadHeartRate: Boolean
        get() = grantedPermissions.contains(HealthPermission.getReadPermission(HeartRateRecord::class))

    val canWriteHeartRate: Boolean
        get() = grantedPermissions.contains(HealthPermission.getWritePermission(HeartRateRecord::class))
}

class HealthConnectManager(private val context: Context) {

    companion object {
        const val PROVIDER_PACKAGE_NAME = "com.google.android.apps.healthdata"
        const val SAMSUNG_HEALTH_PACKAGE = "com.sec.android.app.shealth"

        val REQUIRED_PERMISSIONS: Set<String> = setOf(
            HealthPermission.getReadPermission(BloodPressureRecord::class),
            HealthPermission.getWritePermission(BloodPressureRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getWritePermission(HeartRateRecord::class)
        )
    }

    fun isSamsungHealthInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(SAMSUNG_HEALTH_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun getAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE_NAME)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (getAvailability() == HealthConnectAvailability.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
    }

    suspend fun getStatus(): HealthConnectStatus {
        val availability = getAvailability()
        val client = if (availability == HealthConnectAvailability.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
        val granted = try {
            client?.permissionController?.getGrantedPermissions() ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
        return HealthConnectStatus(
            availability = availability,
            grantedPermissions = granted,
            requiredPermissions = REQUIRED_PERMISSIONS
        )
    }

    suspend fun writeBloodPressureAndPulse(reading: BloodPressureReadingEntity): Result<String?> {
        val client = getClientOrNull()
            ?: return Result.failure(IllegalStateException("Health Connect is not available on this device."))

        val granted = client.permissionController.getGrantedPermissions()
        val writeBpPerm = HealthPermission.getWritePermission(BloodPressureRecord::class)
        if (!granted.contains(writeBpPerm)) {
            return Result.failure(SecurityException("Blood pressure write permission is not granted."))
        }

        val instant = Instant.ofEpochMilli(reading.timestampMillis)
        val zoneOffset = ZoneOffset.systemDefault().rules.getOffset(instant)

        val recordsToInsert = mutableListOf<androidx.health.connect.client.records.Record>()

        val bpRecord = BloodPressureRecord(
            time = instant,
            zoneOffset = zoneOffset,
            systolic = Pressure.millimetersOfMercury(reading.systolicMmHg.toDouble()),
            diastolic = Pressure.millimetersOfMercury(reading.diastolicMmHg.toDouble()),
            bodyPosition = reading.bodyPosition,
            measurementLocation = reading.measurementLocation,
            metadata = Metadata.manualEntry(clientRecordId = reading.clientRecordId)
        )
        recordsToInsert.add(bpRecord)

        val writeHrPerm = HealthPermission.getWritePermission(HeartRateRecord::class)
        val pulse = reading.pulseBpm
        if (pulse != null && pulse in 25..240 && granted.contains(writeHrPerm)) {
            val startInstant = instant.minusSeconds(15)
            val hrRecord = HeartRateRecord(
                startTime = startInstant,
                startZoneOffset = zoneOffset,
                endTime = instant,
                endZoneOffset = zoneOffset,
                samples = listOf(
                    HeartRateRecord.Sample(
                        time = instant,
                        beatsPerMinute = pulse.toLong()
                    )
                ),
                metadata = Metadata.manualEntry(clientRecordId = "${reading.clientRecordId}_hr")
            )
            recordsToInsert.add(hrRecord)
        }

        return try {
            val response = client.insertRecords(recordsToInsert)
            Result.success(response.recordIdsList.firstOrNull())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeHeartRateOnly(
        bpm: Int,
        timestampMillis: Long = System.currentTimeMillis(),
        clientRecordId: String
    ): Result<String?> {
        val client = getClientOrNull()
            ?: return Result.failure(IllegalStateException("Health Connect is not available on this device."))

        val granted = client.permissionController.getGrantedPermissions()
        val writeHrPerm = HealthPermission.getWritePermission(HeartRateRecord::class)
        if (!granted.contains(writeHrPerm)) {
            return Result.failure(SecurityException("Heart rate write permission is not granted."))
        }

        val endInstant = Instant.ofEpochMilli(timestampMillis)
        val startInstant = endInstant.minusSeconds(15)
        val zoneOffset = ZoneOffset.systemDefault().rules.getOffset(endInstant)

        val hrRecord = HeartRateRecord(
            startTime = startInstant,
            startZoneOffset = zoneOffset,
            endTime = endInstant,
            endZoneOffset = zoneOffset,
            samples = listOf(HeartRateRecord.Sample(time = endInstant, beatsPerMinute = bpm.toLong())),
            metadata = Metadata.manualEntry(clientRecordId = clientRecordId)
        )

        return try {
            val response = client.insertRecords(listOf(hrRecord))
            Result.success(response.recordIdsList.firstOrNull())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readRecentBloodPressureRecords(daysBack: Long = 30): Result<List<BloodPressureReadingEntity>> {
        val client = getClientOrNull()
            ?: return Result.failure(IllegalStateException("Health Connect is not available on this device."))

        val granted = client.permissionController.getGrantedPermissions()
        val readBpPerm = HealthPermission.getReadPermission(BloodPressureRecord::class)
        if (!granted.contains(readBpPerm)) {
            return Result.failure(SecurityException("Blood pressure read permission is not granted."))
        }

        val endTime = Instant.now()
        val startTime = endTime.minusSeconds(daysBack * 24L * 3600L)

        return try {
            val bpResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = BloodPressureRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                )
            )

            val hrSamples: List<Pair<Long, Int>> = if (
                granted.contains(HealthPermission.getReadPermission(HeartRateRecord::class))
            ) {
                val hrResponse = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
                    )
                )
                hrResponse.records.flatMap { rec ->
                    rec.samples.map { sample ->
                        sample.time.toEpochMilli() to sample.beatsPerMinute.toInt()
                    }
                }
            } else {
                emptyList()
            }

            val entities = bpResponse.records.map { record ->
                val recordTimeMs = record.time.toEpochMilli()
                val nearestPulse = hrSamples
                    .minByOrNull { (sampleTime, _) -> abs(sampleTime - recordTimeMs) }
                    ?.takeIf { (sampleTime, _) -> abs(sampleTime - recordTimeMs) <= 120_000L }
                    ?.second

                val originPackage = record.metadata.dataOrigin.packageName
                val isFromThisApp = originPackage == context.packageName
                val label = when {
                    isFromThisApp -> "PulseSync BP"
                    originPackage == SAMSUNG_HEALTH_PACKAGE -> "Samsung Health"
                    else -> "Health Connect ($originPackage)"
                }

                BloodPressureReadingEntity(
                    clientRecordId = record.metadata.clientRecordId ?: record.metadata.id,
                    timestampMillis = recordTimeMs,
                    systolicMmHg = record.systolic.inMillimetersOfMercury.toInt(),
                    diastolicMmHg = record.diastolic.inMillimetersOfMercury.toInt(),
                    pulseBpm = nearestPulse,
                    bodyPosition = record.bodyPosition,
                    measurementLocation = record.measurementLocation,
                    sourceLabel = label,
                    fingerprintVerified = false,
                    syncedToHealthConnect = true,
                    healthConnectRecordId = record.metadata.id
                )
            }
            Result.success(entities)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteBloodPressureRecord(reading: BloodPressureReadingEntity) {
        val client = getClientOrNull() ?: return
        val granted = client.permissionController.getGrantedPermissions()
        if (!granted.contains(HealthPermission.getWritePermission(BloodPressureRecord::class))) return

        try {
            val hcId = reading.healthConnectRecordId
            if (!hcId.isNullOrBlank()) {
                client.deleteRecords(
                    recordType = BloodPressureRecord::class,
                    recordIdsList = listOf(hcId),
                    clientRecordIdsList = emptyList()
                )
            } else {
                client.deleteRecords(
                    recordType = BloodPressureRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = listOf(reading.clientRecordId)
                )
            }
        } catch (_: Exception) {
            // Best-effort remote deletion; local record still deleted
        }
    }

    fun openSamsungHealth() {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(SAMSUNG_HEALTH_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(launchIntent)
                return
            } catch (_: Exception) {
            }
        }
        val playIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$SAMSUNG_HEALTH_PACKAGE")
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(playIntent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$SAMSUNG_HEALTH_PACKAGE")
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(webIntent)
        }
    }

    fun openHealthConnectSettings() {
        val intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            openProviderPlayStore()
        }
    }

    fun openProviderPlayStore() {
        val uriString =
            "market://details?id=$PROVIDER_PACKAGE_NAME&url=healthconnect%3A%2F%2Fonboarding"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setPackage("com.android.vending")
            data = Uri.parse(uriString)
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$PROVIDER_PACKAGE_NAME")
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(webIntent)
        }
    }
}
