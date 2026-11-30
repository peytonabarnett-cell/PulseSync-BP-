package com.example

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.biometric.BiometricHelper
import com.example.health.HealthConnectManager
import com.example.ui.VitalsViewModel
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.theme.PulseSyncTheme
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.outlined.Fingerprint
import kotlinx.coroutines.launch

sealed class AppRoute(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Scan : AppRoute(
        route = "scan",
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Filled.MonitorHeart,
        unselectedIcon = Icons.Outlined.MonitorHeart
    )

    data object Trends : AppRoute(
        route = "trends",
        labelRes = R.string.nav_trends,
        selectedIcon = Icons.Filled.Timeline,
        unselectedIcon = Icons.Outlined.Timeline
    )

    data object Sim : AppRoute(
        route = "sim",
        labelRes = R.string.nav_sim,
        selectedIcon = Icons.Filled.Fingerprint,
        unselectedIcon = Icons.Outlined.Fingerprint
    )

    data object Connect : AppRoute(
        route = "connect",
        labelRes = R.string.nav_connect,
        selectedIcon = Icons.Filled.HealthAndSafety,
        unselectedIcon = Icons.Outlined.HealthAndSafety
    )
}

private val TOP_DESTINATIONS = listOf(AppRoute.Scan, AppRoute.Trends, AppRoute.Sim, AppRoute.Connect)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PulseSyncTheme {
                PulseSyncApp(activity = this)
            }
        }
    }
}

@Composable
fun PulseSyncApp(
    activity: FragmentActivity,
    viewModel: VitalsViewModel = viewModel()
) {
    val readings by viewModel.readings.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hcStatus by viewModel.healthConnectStatus.collectAsStateWithLifecycle()
    val samsungHealthInstalled by viewModel.samsungHealthInstalled.collectAsStateWithLifecycle()
    val gloryFitInstalled by viewModel.gloryFitInstalled.collectAsStateWithLifecycle()
    val biometricAvailability by viewModel.biometricAvailability.collectAsStateWithLifecycle()
    val ppgSnapshot by viewModel.ppgSnapshot.collectAsStateWithLifecycle()
    val isOpticalScanning by viewModel.isOpticalScanning.collectAsStateWithLifecycle()
    val capturedPulseBpm by viewModel.capturedPulseBpm.collectAsStateWithLifecycle()
    val capturedHrvMs by viewModel.capturedHrvMs.collectAsStateWithLifecycle()
    val fingerprintVerified by viewModel.fingerprintVerified.collectAsStateWithLifecycle()
    val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshStatuses()
    }

    val requestHcPermissionsLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.refreshStatuses()
        coroutineScope.launch {
            if (granted.containsAll(HealthConnectManager.REQUIRED_PERMISSIONS)) {
                snackbarHostState.showSnackbar("Google Health Connect permissions granted.")
            } else {
                snackbarHostState.showSnackbar("Some Health Connect permissions were not granted.")
            }
        }
    }

    val launchHcPermissionPrompt = {
        requestHcPermissionsLauncher.launch(HealthConnectManager.REQUIRED_PERMISSIONS)
    }

    if (!isAppUnlocked) {
        BiometricLockOverlay(
            onUnlockClick = {
                BiometricHelper.authenticateForAppUnlock(
                    activity = activity,
                    onUnlocked = { viewModel.markAppUnlocked() },
                    onError = { err ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                    }
                )
            }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoute.Scan.route

    val navigateTo: (AppRoute) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoute.Scan.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoute.Scan.route) {
                        ScanScreen(
                            settings = settings,
                            healthConnectStatus = hcStatus,
                            biometricAvailability = biometricAvailability,
                            ppgSnapshot = ppgSnapshot,
                            isOpticalScanning = isOpticalScanning,
                            capturedPulseBpm = capturedPulseBpm,
                            capturedHrvMs = capturedHrvMs,
                            fingerprintVerified = fingerprintVerified,
                            isBusy = isBusy,
                            onStartOpticalScan = viewModel::startOpticalScan,
                            onStopOpticalScan = viewModel::stopOpticalScan,
                            onPpgSnapshot = viewModel::updatePpgSnapshot,
                            onSavePulseOnly = viewModel::savePulseOnlyToHealthConnect,
                            onClearCapturedPulse = viewModel::clearCapturedPulse,
                            onFingerprintVerifiedChanged = viewModel::setFingerprintVerified,
                            onSaveBloodPressure = viewModel::saveBloodPressureReading,
                            onRequestHealthConnectPermissions = launchHcPermissionPrompt,
                            onNavigateToConnect = { navigateTo(AppRoute.Connect) },
                            onDismissDisclaimer = viewModel::dismissDisclaimerBanner,
                            onShowMessage = { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    composable(AppRoute.Trends.route) {
                        TrendsScreen(
                            readings = readings,
                            isBusy = isBusy,
                            onSyncPending = viewModel::syncPendingReadings,
                            onImportFromHealthConnect = viewModel::importFromHealthConnect,
                            onSyncWithSamsungHealth = viewModel::syncWithSamsungHealth,
                            onDeleteReading = viewModel::deleteReading,
                            onGoToScan = { navigateTo(AppRoute.Scan) }
                        )
                    }

                    composable(AppRoute.Sim.route) {
                        SimulatorScreen(
                            settings = settings,
                            isBusy = isBusy,
                            onSaveSimulatedReading = { sys, dia, pulse, pos, loc ->
                                viewModel.saveBloodPressureReading(
                                    systolic = sys,
                                    diastolic = dia,
                                    pulseBpm = pulse,
                                    bodyPosition = pos,
                                    measurementLocation = loc,
                                    notes = "Simulated check",
                                    fingerprintVerified = false,
                                    fromOpticalScan = false,
                                    customSourceLabel = "Fingerprint Simulator"
                                )
                            }
                        )
                    }

                    composable(AppRoute.Connect.route) {
                        ConnectScreen(
                            settings = settings,
                            healthConnectStatus = hcStatus,
                            samsungHealthInstalled = samsungHealthInstalled,
                            gloryFitInstalled = gloryFitInstalled,
                            biometricAvailability = biometricAvailability,
                            isBusy = isBusy,
                            onRequestPermissions = launchHcPermissionPrompt,
                            onSyncPending = viewModel::syncPendingReadings,
                            onImportFromHealthConnect = viewModel::importFromHealthConnect,
                            onSyncWithSamsungHealth = viewModel::syncWithSamsungHealth,
                            onOpenSamsungHealth = viewModel::openSamsungHealth,
                            onSendGloryFitReminder = viewModel::sendGloryFitWatchReminder,
                            onToggleDailyWatchReminder = viewModel::setDailyWatchReminder,
                            onOpenGloryFitApp = viewModel::openGloryFitApp,
                            onOpenHealthConnectSettings = viewModel::openHealthConnectSettings,
                            onInstallOrUpdateHealthConnect = viewModel::openProviderPlayStore,
                            onToggleBiometricOnLaunch = viewModel::setRequireBiometricOnLaunch,
                            onToggleVerifyFingerprintOnScan = viewModel::setVerifyFingerprintOnScan,
                            onDefaultBodyPositionChange = viewModel::setDefaultBodyPosition,
                            onDefaultLocationChange = viewModel::setDefaultMeasurementLocation,
                            onShowMessage = { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BiometricLockOverlay(
    onUnlockClick: () -> Unit
) {
    LaunchedEffect(Unit) {
        onUnlockClick()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Verify your fingerprint to access blood pressure records.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onUnlockClick,
                    modifier = Modifier.testTag("unlock_biometric_button")
                ) {
                    Text("Unlock with Fingerprint")
                }
            }
        }
    }
}
