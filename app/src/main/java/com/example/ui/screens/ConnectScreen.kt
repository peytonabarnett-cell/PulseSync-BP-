package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.PermissionsRationaleActivity
import com.example.R
import com.example.biometric.BiometricAvailability
import com.example.data.BodyPositionOption
import com.example.data.MeasurementLocationOption
import com.example.data.UserSettings
import com.example.health.HealthConnectAvailability
import com.example.health.HealthConnectStatus
import com.example.notifications.ReminderHelper
import com.example.ui.theme.MonoFontFamily
import com.example.widget.PulseSyncWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectScreen(
    settings: UserSettings,
    healthConnectStatus: HealthConnectStatus,
    samsungHealthInstalled: Boolean,
    gloryFitInstalled: Boolean,
    biometricAvailability: BiometricAvailability,
    isBusy: Boolean,
    onRequestPermissions: () -> Unit,
    onSyncPending: () -> Unit,
    onImportFromHealthConnect: () -> Unit,
    onSyncWithSamsungHealth: () -> Unit,
    onOpenSamsungHealth: () -> Unit,
    onSendGloryFitReminder: () -> Unit,
    onToggleDailyWatchReminder: (Boolean) -> Unit,
    onOpenGloryFitApp: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onInstallOrUpdateHealthConnect: () -> Unit,
    onToggleBiometricOnLaunch: (Boolean) -> Unit,
    onToggleVerifyFingerprintOnScan: (Boolean) -> Unit,
    onDefaultBodyPositionChange: (Int) -> Unit,
    onDefaultLocationChange: (Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingNotificationAction?.invoke()
        } else {
            onShowMessage("Notification permission denied. Enable notifications so GloryFit can mirror reminders.")
        }
        pendingNotificationAction = null
    }

    val runWithNotificationPermission: (() -> Unit) -> Unit = { action ->
        if (ReminderHelper.hasNotificationPermission(context) ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            action()
        } else {
            pendingNotificationAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
            Column {
                Text(
                    text = stringResource(R.string.connect_header_title),
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Manage Health Connect data permissions & biometric security",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Health Connect Status Card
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
                            Icon(
                                imageVector = Icons.Default.HealthAndSafety,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Health Connect Integration",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = when (healthConnectStatus.availability) {
                                        HealthConnectAvailability.AVAILABLE ->
                                            if (healthConnectStatus.allPermissionsGranted) {
                                                "All Blood Pressure & Heart Rate permissions active"
                                            } else {
                                                "Available — permissions needed for sync"
                                            }
                                        HealthConnectAvailability.UPDATE_REQUIRED ->
                                            "Health Connect app update required"
                                        HealthConnectAvailability.UNAVAILABLE ->
                                            "Health Connect is unavailable on this device"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Permission Matrix
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PermissionRow(
                                label = "Read Blood Pressure",
                                granted = healthConnectStatus.canReadBloodPressure
                            )
                            PermissionRow(
                                label = "Write Blood Pressure",
                                granted = healthConnectStatus.canWriteBloodPressure
                            )
                            PermissionRow(
                                label = "Read Heart Rate",
                                granted = healthConnectStatus.canReadHeartRate
                            )
                            PermissionRow(
                                label = "Write Heart Rate",
                                granted = healthConnectStatus.canWriteHeartRate
                            )
                        }
                    }

                    settings.lastHealthConnectSyncMillis?.let { lastSync ->
                        val fmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
                        Text(
                            text = "Last sync: ${fmt.format(Date(lastSync))}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    when (healthConnectStatus.availability) {
                        HealthConnectAvailability.AVAILABLE -> {
                            Button(
                                onClick = onRequestPermissions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("grant_hc_permissions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HealthAndSafety,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (healthConnectStatus.allPermissionsGranted) {
                                        "Review Permissions"
                                    } else {
                                        stringResource(R.string.grant_hc_permissions)
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onSyncPending,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("connect_sync_now_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Push Pending")
                                }
                                OutlinedButton(
                                    onClick = onImportFromHealthConnect,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("connect_import_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pull Records")
                                }
                            }

                            OutlinedButton(
                                onClick = onOpenHealthConnectSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_hc_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.open_hc_settings))
                            }
                        }

                        HealthConnectAvailability.UPDATE_REQUIRED -> {
                            Button(
                                onClick = onInstallOrUpdateHealthConnect,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("install_hc_button")
                            ) {
                                Text(stringResource(R.string.install_hc_prompt))
                            }
                        }

                        HealthConnectAvailability.UNAVAILABLE -> {
                            Text(
                                text = "Health Connect requires Android 9+ with the Health Connect framework or app installed. Readings remain safely stored locally until available.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Samsung Health Sync Card (via Health Connect bridge)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Samsung Health Sync",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (samsungHealthInstalled) {
                                    "Samsung Health detected • Syncs via Health Connect"
                                } else {
                                    "Samsung Health not installed • Syncs via Health Connect"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (samsungHealthInstalled) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Sync
                            },
                            contentDescription = null,
                            tint = if (samsungHealthInstalled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Text(
                        text = "To mirror Blood Pressure & Heart Rate with Samsung Health, open Samsung Health -> Settings -> Health Connect and enable Blood Pressure permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (healthConnectStatus.availability == HealthConnectAvailability.AVAILABLE &&
                                    !healthConnectStatus.allPermissionsGranted
                                ) {
                                    onRequestPermissions()
                                } else {
                                    onSyncWithSamsungHealth()
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("sync_samsung_health_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Samsung Health")
                        }

                        OutlinedButton(
                            onClick = onOpenSamsungHealth,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_samsung_health_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (samsungHealthInstalled) "Open" else "Install")
                        }
                    }
                }
            }

            // GloryFit Smartwatch App Reminder Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GloryFit Smartwatch Reminder",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (gloryFitInstalled) {
                                    "GloryFit app detected • Ready for watch alerts"
                                } else {
                                    "GloryFit not installed • Install to forward alerts"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Watch,
                            contentDescription = null,
                            tint = if (gloryFitInstalled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Text(
                        text = "Open GloryFit -> Device -> App Reminder and toggle PulseSync BP on. Any reminder sent here will buzz on your GloryFit smartwatch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                runWithNotificationPermission {
                                    onSendGloryFitReminder()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("send_gloryfit_reminder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send Watch Reminder")
                        }

                        OutlinedButton(
                            onClick = onOpenGloryFitApp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_gloryfit_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (gloryFitInstalled) "GloryFit" else "Install")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Daily 9:00 AM Watch Reminder",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "Post a daily BP check notification for your GloryFit watch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.dailyWatchReminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    runWithNotificationPermission {
                                        onToggleDailyWatchReminder(true)
                                    }
                                } else {
                                    onToggleDailyWatchReminder(false)
                                }
                            },
                            modifier = Modifier.testTag("switch_daily_watch_reminder")
                        )
                    }
                }
            }

            // Biometric Fingerprint Security Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Fingerprint & Biometric Security",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = biometricAvailability.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.biometric_per_scan_title),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.biometric_per_scan_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.verifyFingerprintOnScan,
                            onCheckedChange = onToggleVerifyFingerprintOnScan,
                            modifier = Modifier.testTag("switch_verify_on_scan")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.biometric_lock_title),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.biometric_lock_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.requireBiometricOnLaunch,
                            onCheckedChange = onToggleBiometricOnLaunch,
                            modifier = Modifier.testTag("switch_biometric_lock")
                        )
                    }
                }
            }

            // Default Measurement Metadata Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Default Health Connect Metadata",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Text(
                        text = "Default Body Position",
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
                                    selected = settings.defaultBodyPosition == option.hcValue,
                                    onClick = { onDefaultBodyPositionChange(option.hcValue) },
                                    label = { Text(option.label) }
                                )
                            }
                    }

                    Text(
                        text = "Default Cuff Location",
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
                                    selected = settings.defaultMeasurementLocation == option.hcValue,
                                    onClick = { onDefaultLocationChange(option.hcValue) },
                                    label = { Text(option.label) }
                                )
                            }
                    }
                }
            }

            // Home Screen Shortcut & Widget Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Home Screen Shortcut & Widget",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Pin PulseSync BP or add a live BP card to your Android home screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val requested = PulseSyncWidgetProvider.pinAppShortcut(context)
                                onShowMessage(
                                    if (requested) {
                                        "Confirm the launcher prompt to pin PulseSync BP to your home screen."
                                    } else {
                                        "Your launcher does not support pinning shortcuts automatically. Drag PulseSync BP from the app drawer."
                                    }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pin_app_shortcut_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pin App")
                        }

                        OutlinedButton(
                            onClick = {
                                val requested = PulseSyncWidgetProvider.pinWidget(context)
                                onShowMessage(
                                    if (requested) {
                                        "Confirm to place the PulseSync BP widget on your home screen."
                                    } else {
                                        "Long-press your home screen and choose Widgets -> PulseSync BP."
                                    }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pin_bp_widget_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Widgets,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Widget")
                        }
                    }
                }
            }

            // Privacy & Medical Accuracy Card
            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(context, PermissionsRationaleActivity::class.java))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("view_privacy_rationale_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PrivacyTip,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("View Health Connect Privacy & Sensor Policy")
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (granted) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (granted) "Granted" else "Not granted",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
            )
        }
    }
}
