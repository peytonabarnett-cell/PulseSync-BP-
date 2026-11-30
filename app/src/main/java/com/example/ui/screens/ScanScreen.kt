package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.biometric.BiometricAvailability
import com.example.biometric.BiometricHelper
import com.example.data.BloodPressureCategory
import com.example.data.BodyPositionOption
import com.example.data.MeasurementLocationOption
import com.example.data.UserSettings
import com.example.health.HealthConnectAvailability
import com.example.health.HealthConnectStatus
import com.example.sensor.PpgSignalSnapshot
import com.example.ui.components.CameraPpgScannerEffect
import com.example.ui.components.FingerprintPulseRing
import com.example.ui.components.PpgWaveformCanvas
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanScreen(
    settings: UserSettings,
    healthConnectStatus: HealthConnectStatus,
    biometricAvailability: BiometricAvailability,
    ppgSnapshot: PpgSignalSnapshot,
    isOpticalScanning: Boolean,
    capturedPulseBpm: Int?,
    capturedHrvMs: Int?,
    fingerprintVerified: Boolean,
    isBusy: Boolean,
    onStartOpticalScan: () -> Unit,
    onStopOpticalScan: () -> Unit,
    onPpgSnapshot: (PpgSignalSnapshot) -> Unit,
    onSavePulseOnly: (Int) -> Unit,
    onClearCapturedPulse: () -> Unit,
    onFingerprintVerifiedChanged: (Boolean) -> Unit,
    onSaveBloodPressure: (
        systolic: Int,
        diastolic: Int,
        pulseBpm: Int?,
        bodyPosition: Int,
        measurementLocation: Int,
        notes: String,
        fingerprintVerified: Boolean,
        fromOpticalScan: Boolean
    ) -> Unit,
    onRequestHealthConnectPermissions: () -> Unit,
    onNavigateToConnect: () -> Unit,
    onDismissDisclaimer: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            onStartOpticalScan()
        } else {
            onShowMessage("Camera permission denied. You can still log cuff readings directly below.")
        }
    }

    if (isOpticalScanning && hasCameraPermission) {
        CameraPpgScannerEffect(
            isScanning = true,
            onSnapshot = onPpgSnapshot,
            onCameraError = { err ->
                onStopOpticalScan()
                onShowMessage(err)
            }
        )
    }

    var systolic by rememberSaveable { mutableIntStateOf(118) }
    var diastolic by rememberSaveable { mutableIntStateOf(76) }
    var manualPulse by rememberSaveable { mutableIntStateOf(72) }
    var includePulse by rememberSaveable { mutableStateOf(true) }
    var bodyPosition by rememberSaveable { mutableIntStateOf(settings.defaultBodyPosition) }
    var measurementLocation by rememberSaveable {
        mutableIntStateOf(settings.defaultMeasurementLocation)
    }
    var notes by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(settings.defaultBodyPosition, settings.defaultMeasurementLocation) {
        bodyPosition = settings.defaultBodyPosition
        measurementLocation = settings.defaultMeasurementLocation
    }

    LaunchedEffect(capturedPulseBpm) {
        if (capturedPulseBpm != null) {
            manualPulse = capturedPulseBpm
            includePulse = true
        }
    }

    val category = remember(systolic, diastolic) {
        BloodPressureCategory.classify(systolic, diastolic)
    }

    val triggerFingerprintPrompt: ((afterVerified: () -> Unit) -> Unit) = { afterAction ->
        if (activity != null && biometricAvailability.canPrompt) {
            BiometricHelper.authenticateForScan(
                activity = activity,
                onVerified = {
                    onFingerprintVerifiedChanged(true)
                    afterAction()
                },
                onFallback = {
                    onFingerprintVerifiedChanged(false)
                    afterAction()
                },
                onError = { err ->
                    onShowMessage(err)
                    afterAction()
                }
            )
        } else {
            afterAction()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Editorial Header + Health Connect Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.scan_header_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Optical PPG pulse + biometric-signed cuff sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                HealthConnectPill(
                    status = healthConnectStatus,
                    onClick = {
                        if (healthConnectStatus.availability == HealthConnectAvailability.AVAILABLE &&
                            !healthConnectStatus.allPermissionsGranted
                        ) {
                            onRequestHealthConnectPermissions()
                        } else {
                            onNavigateToConnect()
                        }
                    }
                )
            }

            // Medical & Sensor Honesty Banner
            AnimatedVisibility(visible = !settings.disclaimerBannerDismissed) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.medical_disclaimer_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.medical_disclaimer_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDismissDisclaimer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dismiss_disclaimer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss medical notice"
                            )
                        }
                    }
                }
            }

            // 1. Optical Fingertip Pulse + Fingerprint Scanner Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FingerprintPulseRing(
                                    isScanning = isOpticalScanning,
                                    fingerDetected = ppgSnapshot.fingerDetected,
                                    fingerprintVerified = fingerprintVerified
                                )
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = if (fingerprintVerified) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Fingertip Optical Pulse",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = when {
                                        isOpticalScanning && ppgSnapshot.fingerDetected ->
                                            "Signal lock (${ppgSnapshot.signalQualityPercent}%) • ${ppgSnapshot.elapsedSeconds}s"
                                        isOpticalScanning ->
                                            "Cover rear camera & flash gently with fingertip"
                                        capturedPulseBpm != null ->
                                            "Captured $capturedPulseBpm BPM" +
                                                (capturedHrvMs?.let { " • HRV $it ms" } ?: "")
                                        else ->
                                            "Measures real pulse BPM via rear camera PPG"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Fingerprint identity verification chip
                        FilterChip(
                            selected = fingerprintVerified,
                            onClick = {
                                if (activity != null && biometricAvailability.canPrompt) {
                                    BiometricHelper.authenticateForScan(
                                        activity = activity,
                                        onVerified = {
                                            onFingerprintVerifiedChanged(true)
                                            onShowMessage("Fingerprint identity verified.")
                                        },
                                        onFallback = { },
                                        onError = { onShowMessage(it) }
                                    )
                                } else {
                                    onShowMessage(biometricAvailability.label)
                                }
                            },
                            label = {
                                Text(
                                    text = if (fingerprintVerified) "Verified" else "Verify ID",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (fingerprintVerified) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        Icons.Default.Fingerprint
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("fingerprint_verify_chip")
                        )
                    }

                    // Live PPG Waveform Canvas + BPM readout
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PpgWaveformCanvas(
                                waveform = ppgSnapshot.waveform,
                                fingerDetected = ppgSnapshot.fingerDetected,
                                isScanning = isOpticalScanning
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    val displayBpm = if (isOpticalScanning) {
                                        ppgSnapshot.liveBpm
                                    } else {
                                        capturedPulseBpm
                                    }
                                    Text(
                                        text = displayBpm?.let { "$it BPM" } ?: "-- BPM",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = MonoFontFamily
                                        )
                                    )
                                }

                                val hrv = if (isOpticalScanning) {
                                    ppgSnapshot.hrvRmssdMs
                                } else {
                                    capturedHrvMs
                                }
                                Text(
                                    text = hrv?.let { "HRV ${it}ms" } ?: "PPG Waveform",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!isOpticalScanning) {
                            OutlinedButton(
                                onClick = {
                                    if (hasCameraPermission) {
                                        onStartOpticalScan()
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("start_optical_scan_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.start_optical_scan))
                            }
                        } else {
                            Button(
                                onClick = onStopOpticalScan,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("stop_optical_scan_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.stop_optical_scan))
                            }
                        }

                        if (!isOpticalScanning && capturedPulseBpm != null) {
                            TextButton(
                                onClick = { onSavePulseOnly(capturedPulseBpm) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("sync_pulse_only_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sync HR")
                            }
                        }
                    }
                }
            }

            // 2. Blood Pressure Cuff Pairing & Biometric Health Connect Log Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Blood Pressure Reading",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Enter cuff values to pair & sync to Health Connect",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            color = category.color.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = category.color,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Systolic & Diastolic Precision Steppers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PressureStepperCard(
                            label = "SYSTOLIC",
                            unit = "mmHg",
                            value = systolic,
                            range = 60..240,
                            accentColor = MaterialTheme.colorScheme.primary,
                            onValueChange = {
                                systolic = it
                                if (diastolic >= systolic) {
                                    diastolic = (systolic - 10).coerceAtLeast(35)
                                }
                            },
                            tagPrefix = "systolic",
                            modifier = Modifier.weight(1f)
                        )
                        PressureStepperCard(
                            label = "DIASTOLIC",
                            unit = "mmHg",
                            value = diastolic,
                            range = 35..150,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            onValueChange = {
                                diastolic = it.coerceAtMost(systolic - 5)
                            },
                            tagPrefix = "diastolic",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Fine Sliders for quick adjustment
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Slider(
                            value = systolic.toFloat(),
                            onValueChange = {
                                val next = it.toInt()
                                systolic = next
                                if (diastolic >= next) {
                                    diastolic = (next - 10).coerceAtLeast(35)
                                }
                            },
                            valueRange = 70f..210f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("systolic_slider")
                        )
                        Slider(
                            value = diastolic.toFloat(),
                            onValueChange = {
                                diastolic = it.toInt().coerceAtMost(systolic - 5)
                            },
                            valueRange = 40f..130f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("diastolic_slider")
                        )
                    }

                    // Pulse BPM row (auto-populated from PPG or manually adjustable)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (capturedPulseBpm != null) {
                                        "Optical Pulse Paired"
                                    } else {
                                        "Pulse Rate (Optional)"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = if (includePulse) "$manualPulse BPM" else "Omitted",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = MonoFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        includePulse = true
                                        manualPulse = (manualPulse - 1).coerceAtLeast(35)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pulse_minus_button")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease pulse")
                                }
                                IconButton(
                                    onClick = {
                                        includePulse = true
                                        manualPulse = (manualPulse + 1).coerceAtMost(210)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pulse_plus_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase pulse")
                                }
                                if (capturedPulseBpm != null) {
                                    TextButton(
                                        onClick = {
                                            onClearCapturedPulse()
                                            includePulse = false
                                        }
                                    ) {
                                        Text("Clear")
                                    }
                                }
                            }
                        }
                    }

                    // Body Position Chips (Health Connect BloodPressureRecord metadata)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Body Position",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BodyPositionOption.entries
                                .filter { it != BodyPositionOption.UNKNOWN }
                                .forEach { option ->
                                    FilterChip(
                                        selected = bodyPosition == option.hcValue,
                                        onClick = { bodyPosition = option.hcValue },
                                        label = { Text(option.label) },
                                        modifier = Modifier.testTag("pos_chip_${option.name.lowercase()}")
                                    )
                                }
                        }
                    }

                    // Measurement Location Chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Cuff Location",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MeasurementLocationOption.entries
                                .filter { it != MeasurementLocationOption.UNKNOWN }
                                .forEach { option ->
                                    FilterChip(
                                        selected = measurementLocation == option.hcValue,
                                        onClick = { measurementLocation = option.hcValue },
                                        label = { Text(option.label) },
                                        modifier = Modifier.testTag("loc_chip_${option.name.lowercase()}")
                                    )
                                }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Context note (e.g. morning rest, post-walk)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reading_notes_input")
                    )

                    Text(
                        text = category.guidance,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Primary Save & Sync CTA
                    Button(
                        onClick = {
                            val doSave = { verifiedNow: Boolean ->
                                onSaveBloodPressure(
                                    systolic,
                                    diastolic,
                                    if (includePulse) manualPulse else null,
                                    bodyPosition,
                                    measurementLocation,
                                    notes,
                                    verifiedNow,
                                    capturedPulseBpm != null
                                )
                                notes = ""
                            }

                            if (settings.verifyFingerprintOnScan &&
                                !fingerprintVerified &&
                                biometricAvailability.canPrompt &&
                                activity != null
                            ) {
                                triggerFingerprintPrompt {
                                    doSave(true)
                                }
                            } else {
                                doSave(fingerprintVerified)
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("save_sync_bp_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = if (settings.verifyFingerprintOnScan && biometricAvailability.canPrompt) {
                                    Icons.Default.Fingerprint
                                } else {
                                    Icons.Default.HealthAndSafety
                                },
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (healthConnectStatus.canWriteBloodPressure) {
                                    stringResource(R.string.save_and_sync_cta)
                                } else {
                                    stringResource(R.string.save_local_cta)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PressureStepperCard(
    label: String,
    unit: String,
    value: Int,
    range: IntRange,
    accentColor: androidx.compose.ui.graphics.Color,
    onValueChange: (Int) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onValueChange((value - 1).coerceIn(range)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .testTag("${tagPrefix}_minus_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease $label")
                }
                IconButton(
                    onClick = { onValueChange((value + 1).coerceIn(range)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .testTag("${tagPrefix}_plus_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase $label")
                }
            }
        }
    }
}

@Composable
private fun HealthConnectPill(
    status: HealthConnectStatus,
    onClick: () -> Unit
) {
    val isConnected = status.availability == HealthConnectAvailability.AVAILABLE &&
        status.allPermissionsGranted

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (isConnected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        },
        modifier = Modifier
            .heightIn(min = 40.dp)
            .testTag("hc_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.HealthAndSafety,
                contentDescription = null,
                tint = if (isConnected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = when {
                    isConnected -> "HC Synced"
                    status.availability == HealthConnectAvailability.AVAILABLE -> "Connect HC"
                    else -> "HC Setup"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isConnected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
            )
        }
    }
}
