package com.example.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.records.BloodPressureRecord
import com.example.data.UserSettings
import com.example.ui.components.SevenSegmentDisplay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SimScanState {
    IDLE,
    SCANNING,
    COMPLETE,
    RELEASED_EARLY
}

@Composable
fun SimulatorScreen(
    settings: UserSettings,
    isBusy: Boolean,
    onSaveSimulatedReading: (
        systolic: Int,
        diastolic: Int,
        pulse: Int,
        bodyPosition: Int,
        measurementLocation: Int
    ) -> Unit
) {
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    var soundEnabled by remember { mutableStateOf(false) }
    var vibrationEnabled by remember { mutableStateOf(true) }

    var scanState by remember { mutableStateOf(SimScanState.IDLE) }
    var isPressing by remember { mutableStateOf(false) }
    var autoScanActive by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableFloatStateOf(0f) }

    var displayedSys by remember { mutableIntStateOf(0) }
    var displayedDia by remember { mutableIntStateOf(0) }
    var displayedPulse by remember { mutableIntStateOf(0) }

    var targetSys by remember { mutableIntStateOf(118) }
    var targetDia by remember { mutableIntStateOf(76) }
    var targetPulse by remember { mutableIntStateOf(72) }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val waveSamples = remember { mutableStateListOf<Float>() }

    val toneGenerator = remember {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 55)
        } catch (_: Exception) {
            null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                toneGenerator?.release()
            } catch (_: Exception) {
            }
        }
    }

    // Live clock update on LCD screen
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val isScanningActive = isPressing || autoScanActive

    // Simulated scan loop while finger is held on scanner pad (or auto-scan triggered by quick tap)
    LaunchedEffect(isScanningActive) {
        if (!isScanningActive) {
            if (scanState == SimScanState.SCANNING && scanProgress < 1f) {
                scanState = SimScanState.RELEASED_EARLY
                displayedSys = 0
                displayedDia = 0
                displayedPulse = 0
                waveSamples.clear()
            }
            return@LaunchedEffect
        }

        // Start a fresh simulated scan
        scanState = SimScanState.SCANNING
        scanProgress = 0f
        targetSys = Random.nextInt(112, 129)
        targetDia = Random.nextInt(70, 84)
        targetPulse = Random.nextInt(64, 82)
        waveSamples.clear()

        val totalSteps = 70 // ~3.5 seconds at 50ms per tick
        var tick = 0
        while ((isPressing || autoScanActive) && tick <= totalSteps) {
            val p = tick.toFloat() / totalSteps
            scanProgress = p

            // Synthesize clean ECG/arterial pulse wave spike periodically
            val cyclePos = (tick % 14) / 14f
            val spike = when {
                cyclePos in 0.18f..0.24f -> -0.25f
                cyclePos in 0.25f..0.33f -> 0.95f * sin(((cyclePos - 0.25f) / 0.08f) * PI).toFloat()
                cyclePos in 0.34f..0.41f -> -0.35f * sin(((cyclePos - 0.34f) / 0.07f) * PI).toFloat()
                cyclePos in 0.48f..0.64f -> 0.28f * exp(-((cyclePos - 0.56f) * 18f) * ((cyclePos - 0.56f) * 18f))
                else -> 0f
            }
            waveSamples.add(spike)
            if (waveSamples.size > 72) {
                waveSamples.removeAt(0)
            }

            // Beat feedback on QRS peak
            if (tick % 14 == 4) {
                if (vibrationEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                if (soundEnabled) {
                    toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 45)
                }
            }

            // Ramp LCD digits during scan
            displayedSys = ((targetSys * (0.65f + 0.35f * p)) + Random.nextInt(-3, 4)).toInt()
                .coerceIn(70, 190)
            displayedDia = ((targetDia * (0.65f + 0.35f * p)) + Random.nextInt(-2, 3)).toInt()
                .coerceIn(45, 130)
            displayedPulse = ((targetPulse * (0.80f + 0.20f * p)) + Random.nextInt(-2, 3)).toInt()
                .coerceIn(50, 140)

            tick++
            delay(50L)
        }

        if (isPressing || autoScanActive) {
            displayedSys = targetSys
            displayedDia = targetDia
            displayedPulse = targetPulse
            scanProgress = 1f
            scanState = SimScanState.COMPLETE
            isPressing = false
            autoScanActive = false
            if (vibrationEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
            if (soundEnabled) {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            }
        }
    }

    val timeStr = remember(nowMillis) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateStr = remember(nowMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(nowMillis))
    }

    // Background tile pattern matching the retro clinical monitor aesthetic
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color(0xFFF3F4F6))
                val tileSize = 112.dp.toPx()
                val groutColor = Color(0xFFDCDFE4)
                val highlightColor = Color(0xFFFFFFFF)
                var x = 0f
                while (x < size.width) {
                    drawLine(groutColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                    drawLine(highlightColor, Offset(x + 2.dp.toPx(), 0f), Offset(x + 2.dp.toPx(), size.height), strokeWidth = 1.dp.toPx())
                    x += tileSize
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(groutColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                    drawLine(highlightColor, Offset(0f, y + 2.dp.toPx()), Offset(size.width, y + 2.dp.toPx()), strokeWidth = 1.dp.toPx())
                    y += tileSize
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Prominent Simulation Mode indicator (safety & policy transparency)
            Surface(
                color = Color(0xFF18222E),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.45f)),
                modifier = Modifier.testTag("simulator_mode_badge")
            ) {
                Text(
                    text = "SIMULATION MODE • DEMO CHECK ONLY (NOT MEDICAL)",
                    color = Color(0xFF2DD4BF),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // Brushed-Silver Medical Monitor Unit
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .shadow(10.dp, RoundedCornerShape(34.dp))
                    .clip(RoundedCornerShape(34.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFEAECEF),
                                Color(0xFFD0D4DA),
                                Color(0xFFB5BAC2)
                            )
                        )
                    )
                    .border(2.dp, Color(0xFFF9FAFB), RoundedCornerShape(34.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Green Backlit Digital LCD Screen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFA2BE7C),
                                    Color(0xFF91B16A)
                                )
                            )
                        )
                        .border(3.dp, Color(0xFF6B7268), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 3 LCD Columns: SYS | DIA | PUL
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        LcdMetricColumn(
                            title = "SYS",
                            unit = "mmHg",
                            value = displayedSys,
                            showHeart = false,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(68.dp)
                                .background(Color(0xFF22301C).copy(alpha = 0.25f))
                        )
                        LcdMetricColumn(
                            title = "DIA",
                            unit = "mmHg",
                            value = displayedDia,
                            showHeart = false,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(68.dp)
                                .background(Color(0xFF22301C).copy(alpha = 0.25f))
                        )
                        LcdMetricColumn(
                            title = "PUL",
                            unit = "beats/min",
                            value = displayedPulse,
                            showHeart = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color(0xFF22301C).copy(alpha = 0.28f))
                    )

                    // Bottom Prompt + Live Date/Time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (scanState) {
                                SimScanState.IDLE -> "Place your finger on the\nscanner and wait ...."
                                SimScanState.SCANNING ->
                                    "Scanning fingerprint pulse...\n${(scanProgress * 100).toInt()}% complete"
                                SimScanState.RELEASED_EARLY ->
                                    "Finger lifted too soon.\nHold until scan finishes."
                                SimScanState.COMPLETE ->
                                    "Simulated check complete.\nTap Save or scan again."
                            },
                            color = Color(0xFF0E1810),
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .testTag("sim_lcd_prompt")
                        )

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = timeStr,
                                color = Color(0xFF0E1810),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = dateStr,
                                color = Color(0xFF0E1810),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Pill-Shaped Dark Emerald CRT Oscilloscope Waveform Window
                OscilloscopeWaveformWindow(
                    samples = waveSamples,
                    isScanning = scanState == SimScanState.SCANNING,
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(66.dp)
                )
            }

            // Lower Controls Row: Red Mute Button + Green Vibration Button + Metallic Glowing Fingerprint Pad
            Row(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Red Sound / Mute Button
                    TactileControlCircle(
                        active = soundEnabled,
                        baseColor = Color(0xFFDC2626),
                        icon = if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = if (soundEnabled) "Mute simulator beeps" else "Enable simulator beeps",
                        onClick = { soundEnabled = !soundEnabled },
                        tag = "sim_sound_toggle"
                    )

                    // Green Vibration Toggle Button
                    TactileControlCircle(
                        active = vibrationEnabled,
                        baseColor = Color(0xFF16A34A),
                        icon = Icons.Default.Vibration,
                        contentDescription = if (vibrationEnabled) "Disable pulse vibration" else "Enable pulse vibration",
                        onClick = { vibrationEnabled = !vibrationEnabled },
                        tag = "sim_vibration_toggle"
                    )
                }

                // Glowing Metallic Fingerprint Scanner Pad (Press & Hold, or quick tap)
                FingerprintScannerPad(
                    isScanning = isScanningActive,
                    isComplete = scanState == SimScanState.COMPLETE,
                    onPressStart = {
                        autoScanActive = false
                        isPressing = true
                    },
                    onPressRelease = { durationMs ->
                        if (durationMs < 250L && scanState == SimScanState.SCANNING) {
                            autoScanActive = true
                        }
                        isPressing = false
                    }
                )
            }

            // Save to Log / Health Connect or Reset actions when a simulated scan completes
            if (scanState == SimScanState.COMPLETE) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveSimulatedReading(
                                displayedSys,
                                displayedDia,
                                displayedPulse,
                                settings.defaultBodyPosition,
                                settings.defaultMeasurementLocation
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0D7377),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sim_save_hc_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.HealthAndSafety,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save to Health Connect")
                    }

                    OutlinedButton(
                        onClick = {
                            scanState = SimScanState.IDLE
                            displayedSys = 0
                            displayedDia = 0
                            displayedPulse = 0
                            scanProgress = 0f
                            waveSamples.clear()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sim_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            } else {
                Text(
                    text = "Press and hold the glowing fingerprint pad (or tap once) to run a simulated reading.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4B5563),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 460.dp)
                )
            }
        }
    }
}

@Composable
private fun LcdMetricColumn(
    title: String,
    unit: String,
    value: Int,
    showHeart: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            color = Color(0xFF192715),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = unit,
                color = Color(0xFF283A22),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
            if (showHeart) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color(0xFF283A22),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        SevenSegmentDisplay(
            value = value,
            digits = 3,
            digitWidth = 17.dp,
            digitHeight = 31.dp
        )
    }
}

@Composable
private fun OscilloscopeWaveformWindow(
    samples: List<Float>,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF08140E))
            .border(2.dp, Color(0xFF3F464D), RoundedCornerShape(50))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Fine dark CRT grid
        val step = 10.dp.toPx()
        var x = 0f
        while (x < w) {
            drawLine(Color(0xFF133322), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < h) {
            drawLine(Color(0xFF133322), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            y += step
        }

        // Baseline glow
        drawLine(
            color = Color(0xFF10B981).copy(alpha = 0.25f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 6.dp.toPx()
        )

        if (isScanning && samples.size >= 2) {
            val path = Path()
            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            samples.forEachIndexed { idx, v ->
                val px = idx * stepX
                val py = midY - v * (h * 0.38f)
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = Color(0xFF34D399).copy(alpha = 0.35f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color(0xFF6EE7B7),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else {
            drawLine(
                color = Color(0xFF34D399),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 2.5.dp.toPx()
            )
        }
    }
}

@Composable
private fun TactileControlCircle(
    active: Boolean,
    baseColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = CircleShape,
        shadowElevation = 6.dp,
        color = Color(0xFFE5E7EB),
        border = BorderStroke(2.dp, Color(0xFF9CA3AF)),
        modifier = Modifier
            .size(62.dp)
            .testTag(tag)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .clip(CircleShape)
                .background(if (active) baseColor else baseColor.copy(alpha = 0.72f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun FingerprintScannerPad(
    isScanning: Boolean,
    isComplete: Boolean,
    onPressStart: () -> Unit,
    onPressRelease: (durationMs: Long) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "laser_sweep")
    val sweep by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweep_y"
    )

    // Outer U-shaped brushed metallic bezel
    Box(
        modifier = Modifier
            .size(width = 166.dp, height = 186.dp)
            .shadow(10.dp, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 64.dp, bottomEnd = 64.dp))
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 64.dp, bottomEnd = 64.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFF3F4F6),
                        Color(0xFF9CA3AF),
                        Color(0xFFD1D5DB)
                    )
                )
            )
            .border(
                2.dp,
                Color(0xFF6B7280),
                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 64.dp, bottomEnd = 64.dp)
            )
            .padding(12.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        val start = System.currentTimeMillis()
                        onPressStart()
                        tryAwaitRelease()
                        onPressRelease(System.currentTimeMillis() - start)
                    }
                )
            }
            .testTag("sim_fingerprint_pad"),
        contentAlignment = Alignment.Center
    ) {
        // Inner dark blue optical grid screen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 52.dp, bottomEnd = 52.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0B1524),
                            Color(0xFF10305E),
                            Color(0xFF0F3D73)
                        )
                    )
                )
                .drawBehind {
                    // Blue blueprint grid + scanner corner brackets + scan beam
                    val gridStep = 10.dp.toPx()
                    val gridColor = Color(0xFF38BDF8).copy(alpha = 0.14f)
                    var gx = 0f
                    while (gx < size.width) {
                        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                        gx += gridStep
                    }
                    var gy = 0f
                    while (gy < size.height) {
                        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        gy += gridStep
                    }

                    // Corner reticle brackets
                    val pad = 16.dp.toPx()
                    val len = 14.dp.toPx()
                    val bracketColor = Color(0xFF93C5FD).copy(alpha = 0.75f)
                    val sw = 1.6.dp.toPx()
                    // Top-left
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + len, pad), sw)
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + len), sw)
                    // Top-right
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), sw)
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), sw)
                    // Bottom-left
                    drawLine(bracketColor, Offset(pad, size.height - pad * 1.4f), Offset(pad + len, size.height - pad * 1.4f), sw)
                    drawLine(bracketColor, Offset(pad, size.height - pad * 1.4f), Offset(pad, size.height - pad * 1.4f - len), sw)
                    // Bottom-right
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad * 1.4f), Offset(size.width - pad - len, size.height - pad * 1.4f), sw)
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad * 1.4f), Offset(size.width - pad, size.height - pad * 1.4f - len), sw)

                    if (isScanning) {
                        val beamY = size.height * sweep
                        drawRoundRect(
                            color = Color(0xFF22D3EE).copy(alpha = 0.35f),
                            topLeft = Offset(8.dp.toPx(), beamY - 5.dp.toPx()),
                            size = Size(size.width - 16.dp.toPx(), 10.dp.toPx()),
                            cornerRadius = CornerRadius(5.dp.toPx())
                        )
                        drawLine(
                            color = Color(0xFFA5F3FC),
                            start = Offset(8.dp.toPx(), beamY),
                            end = Offset(size.width - 8.dp.toPx(), beamY),
                            strokeWidth = 2.5.dp.toPx()
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = "Press and hold fingerprint simulator scanner",
                tint = when {
                    isScanning -> Color(0xFFA5F3FC)
                    isComplete -> Color(0xFF6EE7B7)
                    else -> Color(0xFF67E8F9)
                },
                modifier = Modifier.size(88.dp)
            )
        }
    }
}
