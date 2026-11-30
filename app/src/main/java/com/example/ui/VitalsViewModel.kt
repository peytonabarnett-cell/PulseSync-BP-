package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.biometric.BiometricAvailability
import com.example.biometric.BiometricHelper
import com.example.data.AppDatabase
import com.example.data.BloodPressureReadingEntity
import com.example.data.UserPreferencesRepository
import com.example.data.UserSettings
import com.example.data.VitalsRepository
import com.example.health.HealthConnectManager
import com.example.health.HealthConnectStatus
import com.example.sensor.PpgSignalSnapshot
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VitalsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: VitalsRepository = VitalsRepository(
        context = application,
        dao = AppDatabase.getInstance(application).bloodPressureDao(),
        healthConnect = HealthConnectManager(application),
        preferences = UserPreferencesRepository(application)
    )

    val readings: StateFlow<List<BloodPressureReadingEntity>> = repository.readingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _healthConnectStatus = MutableStateFlow(HealthConnectStatus())
    val healthConnectStatus: StateFlow<HealthConnectStatus> = _healthConnectStatus.asStateFlow()

    private val _samsungHealthInstalled = MutableStateFlow(repository.isSamsungHealthInstalled())
    val samsungHealthInstalled: StateFlow<Boolean> = _samsungHealthInstalled.asStateFlow()

    private val _gloryFitInstalled = MutableStateFlow(repository.isGloryFitInstalled())
    val gloryFitInstalled: StateFlow<Boolean> = _gloryFitInstalled.asStateFlow()

    private val _biometricAvailability = MutableStateFlow(
        BiometricHelper.checkAvailability(application)
    )
    val biometricAvailability: StateFlow<BiometricAvailability> = _biometricAvailability.asStateFlow()

    private val _ppgSnapshot = MutableStateFlow(PpgSignalSnapshot())
    val ppgSnapshot: StateFlow<PpgSignalSnapshot> = _ppgSnapshot.asStateFlow()

    private val _isOpticalScanning = MutableStateFlow(false)
    val isOpticalScanning: StateFlow<Boolean> = _isOpticalScanning.asStateFlow()

    private val _capturedPulseBpm = MutableStateFlow<Int?>(null)
    val capturedPulseBpm: StateFlow<Int?> = _capturedPulseBpm.asStateFlow()

    private val _capturedHrvMs = MutableStateFlow<Int?>(null)
    val capturedHrvMs: StateFlow<Int?> = _capturedHrvMs.asStateFlow()

    private val _fingerprintVerified = MutableStateFlow(false)
    val fingerprintVerified: StateFlow<Boolean> = _fingerprintVerified.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(true)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val initialSettings = repository.settingsFlow.first()
            if (initialSettings.requireBiometricOnLaunch) {
                _isAppUnlocked.value = false
            }
            refreshStatuses()
        }
    }

    fun refreshStatuses() {
        _biometricAvailability.value = BiometricHelper.checkAvailability(getApplication())
        _samsungHealthInstalled.value = repository.isSamsungHealthInstalled()
        _gloryFitInstalled.value = repository.isGloryFitInstalled()
        viewModelScope.launch {
            _healthConnectStatus.value = repository.getHealthConnectStatus()
        }
    }

    fun markAppUnlocked() {
        _isAppUnlocked.value = true
    }

    fun setFingerprintVerified(verified: Boolean) {
        _fingerprintVerified.value = verified
    }

    fun startOpticalScan() {
        _ppgSnapshot.value = PpgSignalSnapshot()
        _isOpticalScanning.value = true
    }

    fun updatePpgSnapshot(snapshot: PpgSignalSnapshot) {
        _ppgSnapshot.value = snapshot
        if (snapshot.liveBpm != null) {
            _capturedPulseBpm.value = snapshot.liveBpm
        }
        if (snapshot.hrvRmssdMs != null) {
            _capturedHrvMs.value = snapshot.hrvRmssdMs
        }
    }

    fun stopOpticalScan() {
        val currentBpm = _ppgSnapshot.value.liveBpm
        if (currentBpm != null) {
            _capturedPulseBpm.value = currentBpm
        }
        val currentHrv = _ppgSnapshot.value.hrvRmssdMs
        if (currentHrv != null) {
            _capturedHrvMs.value = currentHrv
        }
        _isOpticalScanning.value = false
    }

    fun clearCapturedPulse() {
        _capturedPulseBpm.value = null
        _capturedHrvMs.value = null
    }

    fun savePulseOnlyToHealthConnect(bpm: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncHeartRateOnly(
                bpm = bpm,
                clientRecordId = UUID.randomUUID().toString()
            )
            _isBusy.value = false
            if (res.isSuccess) {
                _snackbarEvents.tryEmit("Synced $bpm BPM optical pulse to Health Connect.")
            } else {
                _snackbarEvents.tryEmit(
                    res.exceptionOrNull()?.message
                        ?: "Grant Health Connect Heart Rate permission to sync."
                )
            }
            refreshStatuses()
        }
    }

    fun saveBloodPressureReading(
        systolic: Int,
        diastolic: Int,
        pulseBpm: Int?,
        bodyPosition: Int,
        measurementLocation: Int,
        notes: String,
        fingerprintVerified: Boolean,
        fromOpticalScan: Boolean,
        customSourceLabel: String? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val sourceLabel = customSourceLabel ?: when {
                fromOpticalScan && fingerprintVerified -> "Optical Pulse + Cuff (Verified)"
                fromOpticalScan -> "Optical Pulse + Cuff"
                fingerprintVerified -> "Cuff + Fingerprint"
                else -> "Manual Cuff Entry"
            }
            val reading = BloodPressureReadingEntity(
                systolicMmHg = systolic,
                diastolicMmHg = diastolic,
                pulseBpm = pulseBpm,
                hrvMs = _capturedHrvMs.value,
                bodyPosition = bodyPosition,
                measurementLocation = measurementLocation,
                sourceLabel = sourceLabel,
                fingerprintVerified = fingerprintVerified,
                notes = notes.trim()
            )
            val result = repository.saveAndSyncReading(reading)
            _isBusy.value = false
            _fingerprintVerified.value = false
            _snackbarEvents.tryEmit(result.message)
            refreshStatuses()
        }
    }

    fun syncPendingReadings() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncPendingToHealthConnect()
            _isBusy.value = false
            res.onSuccess { count ->
                val msg = if (count == 0) {
                    "All readings are already synced with Health Connect."
                } else {
                    "Synced $count reading${if (count == 1) "" else "s"} to Health Connect."
                }
                _snackbarEvents.tryEmit(msg)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Unable to sync with Health Connect.")
            }
            refreshStatuses()
        }
    }

    fun importFromHealthConnect() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.importFromHealthConnect()
            _isBusy.value = false
            res.onSuccess { count ->
                val msg = if (count == 0) {
                    "No new Health Connect blood pressure records found."
                } else {
                    "Imported $count record${if (count == 1) "" else "s"} from Health Connect."
                }
                _snackbarEvents.tryEmit(msg)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Unable to read from Health Connect.")
            }
            refreshStatuses()
        }
    }

    fun deleteReading(reading: BloodPressureReadingEntity) {
        viewModelScope.launch {
            repository.deleteReading(reading)
            _snackbarEvents.tryEmit("Reading deleted.")
        }
    }

    fun setRequireBiometricOnLaunch(enabled: Boolean) {
        viewModelScope.launch { repository.setRequireBiometricOnLaunch(enabled) }
    }

    fun setVerifyFingerprintOnScan(enabled: Boolean) {
        viewModelScope.launch { repository.setVerifyFingerprintOnScan(enabled) }
    }

    fun setDefaultBodyPosition(position: Int) {
        viewModelScope.launch { repository.setDefaultBodyPosition(position) }
    }

    fun setDefaultMeasurementLocation(location: Int) {
        viewModelScope.launch { repository.setDefaultMeasurementLocation(location) }
    }

    fun dismissDisclaimerBanner() {
        viewModelScope.launch { repository.dismissDisclaimerBanner() }
    }

    fun syncWithSamsungHealth() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncWithSamsungHealth()
            _isBusy.value = false
            res.onSuccess { (pushed, pulled) ->
                val summary = when {
                    pushed == 0 && pulled == 0 ->
                        "Up to date with Health Connect for Samsung Health."
                    else ->
                        "Synced $pushed reading(s) & imported $pulled record(s) via Health Connect for Samsung Health."
                }
                _snackbarEvents.tryEmit(summary)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(
                    err.message ?: "Grant Health Connect permissions to sync with Samsung Health."
                )
            }
            refreshStatuses()
        }
    }

    fun sendGloryFitWatchReminder() {
        val latest = readings.value.firstOrNull()
        val sent = repository.sendWatchReminderNow(latest)
        if (sent) {
            _snackbarEvents.tryEmit(
                "Watch reminder sent! Enable PulseSync BP in GloryFit -> Device -> App Reminder."
            )
        } else {
            _snackbarEvents.tryEmit(
                "Allow notifications so GloryFit can mirror reminders to your watch."
            )
        }
    }

    fun setDailyWatchReminder(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDailyWatchReminderEnabled(enabled)
            _snackbarEvents.tryEmit(
                if (enabled) {
                    "Daily 9:00 AM smartwatch reminder scheduled."
                } else {
                    "Daily smartwatch reminder turned off."
                }
            )
        }
    }

    fun openGloryFitApp() = repository.openGloryFitApp()

    fun openHealthConnectSettings() = repository.openHealthConnectSettings()

    fun openProviderPlayStore() = repository.openProviderPlayStore()

    fun openSamsungHealth() = repository.openSamsungHealth()
}
