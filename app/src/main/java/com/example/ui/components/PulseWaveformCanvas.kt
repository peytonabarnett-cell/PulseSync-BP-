package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.data.BloodPressureReadingEntity
import kotlin.math.abs

@Composable
fun PpgWaveformCanvas(
    waveform: List<Float>,
    fingerDetected: Boolean,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    val infiniteTransition = rememberInfiniteTransition(label = "ppg_idle_pulse")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Subtle clinical grid lines
        val rows = 4
        for (i in 1 until rows) {
            val y = h * i / rows
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
            )
        }

        if (isScanning && fingerDetected && waveform.size >= 4) {
            val path = Path()
            val fillPath = Path()
            val stepX = w / (waveform.size - 1).coerceAtLeast(1)

            waveform.forEachIndexed { idx, value ->
                val x = idx * stepX
                val y = midY - value * (h * 0.38f)
                if (idx == 0) {
                    path.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f),
                        primaryColor.copy(alpha = 0.02f)
                    )
                )
            )
            drawPath(
                path = path,
                color = primaryColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        } else {
            // Baseline waiting trace
            drawLine(
                color = if (isScanning) secondaryColor.copy(alpha = 0.55f) else gridColor,
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (isScanning) {
                val sweepX = phase * w
                drawCircle(
                    color = secondaryColor.copy(alpha = 1f - phase),
                    radius = 10.dp.toPx(),
                    center = Offset(sweepX, midY)
                )
                drawCircle(
                    color = primaryColor,
                    radius = 4.dp.toPx(),
                    center = Offset(sweepX, midY)
                )
            }
        }
    }
}

@Composable
fun FingerprintPulseRing(
    isScanning: Boolean,
    fingerDetected: Boolean,
    fingerprintVerified: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val ringColor = when {
        fingerprintVerified -> secondaryColor
        fingerDetected -> primaryColor
        isScanning -> primaryColor.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ring_pulse")
    val ripple by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_ripple"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension / 2f

        if (isScanning || fingerprintVerified) {
            drawCircle(
                color = ringColor.copy(alpha = 0.14f),
                radius = maxRadius * ripple,
                center = center
            )
        }
        drawCircle(
            color = ringColor.copy(alpha = 0.35f),
            radius = maxRadius * 0.84f,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = ringColor,
            radius = maxRadius * 0.70f,
            center = center,
            style = Stroke(width = 3.dp.toPx())
        )
    }
}

@Composable
fun BloodPressureTrendChart(
    readings: List<BloodPressureReadingEntity>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val systolicColor = MaterialTheme.colorScheme.primary
    val diastolicColor = MaterialTheme.colorScheme.secondary
    val normalBandColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.09f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val chronological = readings.reversed() // oldest -> newest left-to-right

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .pointerInput(chronological) {
                detectTapGestures { offset ->
                    if (chronological.isEmpty()) return@detectTapGestures
                    val paddingX = 16.dp.toPx()
                    val usableW = (size.width - paddingX * 2).coerceAtLeast(1f)
                    val nearestIdx = if (chronological.size == 1) {
                        0
                    } else {
                        chronological.indices.minByOrNull { idx ->
                            val x = paddingX + (idx.toFloat() / (chronological.size - 1)) * usableW
                            abs(x - offset.x)
                        } ?: 0
                    }
                    onSelectIndex(nearestIdx)
                }
            }
    ) {
        val padH = 16.dp.toPx()
        val padV = 14.dp.toPx()
        val usableW = (size.width - padH * 2).coerceAtLeast(1f)
        val usableH = (size.height - padV * 2).coerceAtLeast(1f)

        val minMmHg = 50f
        val maxMmHg = 190f

        fun yFor(mmHg: Int): Float {
            val clamped = mmHg.toFloat().coerceIn(minMmHg, maxMmHg)
            val norm = (clamped - minMmHg) / (maxMmHg - minMmHg)
            return padV + usableH * (1f - norm)
        }

        // Normal reference band (<120 systolic / <80 diastolic)
        val y120 = yFor(120)
        val y80 = yFor(80)
        drawRoundRect(
            color = normalBandColor,
            topLeft = Offset(padH, y120),
            size = Size(usableW, (y80 - y120).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(6.dp.toPx())
        )

        // Threshold dashed lines (140, 120, 80)
        listOf(140, 120, 80).forEach { level ->
            val y = yFor(level)
            drawLine(
                color = if (level == 140) systolicColor.copy(alpha = 0.25f) else gridColor,
                start = Offset(padH, y),
                end = Offset(padH + usableW, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        }

        if (chronological.isEmpty()) return@Canvas

        val sysPoints = mutableListOf<Offset>()
        val diaPoints = mutableListOf<Offset>()

        chronological.forEachIndexed { idx, reading ->
            val x = if (chronological.size == 1) {
                padH + usableW / 2f
            } else {
                padH + (idx.toFloat() / (chronological.size - 1)) * usableW
            }
            sysPoints.add(Offset(x, yFor(reading.systolicMmHg)))
            diaPoints.add(Offset(x, yFor(reading.diastolicMmHg)))
        }

        // Connect systolic & diastolic vertical range bars
        for (i in sysPoints.indices) {
            val isSelected = selectedIndex == i
            drawLine(
                color = if (isSelected) systolicColor.copy(alpha = 0.45f) else gridColor.copy(alpha = 0.6f),
                start = sysPoints[i],
                end = diaPoints[i],
                strokeWidth = if (isSelected) 3.dp.toPx() else 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (sysPoints.size >= 2) {
            val sysPath = Path().apply {
                sysPoints.forEachIndexed { i, p ->
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
            }
            val diaPath = Path().apply {
                diaPoints.forEachIndexed { i, p ->
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
            }
            drawPath(
                path = sysPath,
                color = systolicColor,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = diaPath,
                color = diastolicColor,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Data dots
        sysPoints.forEachIndexed { i, p ->
            val selected = selectedIndex == i
            drawCircle(
                color = if (selected) systolicColor else surfaceColor,
                radius = if (selected) 6.5.dp.toPx() else 4.5.dp.toPx(),
                center = p
            )
            drawCircle(
                color = systolicColor,
                radius = if (selected) 6.5.dp.toPx() else 4.5.dp.toPx(),
                center = p,
                style = Stroke(width = 2.2.dp.toPx())
            )
        }

        diaPoints.forEachIndexed { i, p ->
            val selected = selectedIndex == i
            drawCircle(
                color = if (selected) diastolicColor else surfaceColor,
                radius = if (selected) 6.5.dp.toPx() else 4.5.dp.toPx(),
                center = p
            )
            drawCircle(
                color = diastolicColor,
                radius = if (selected) 6.5.dp.toPx() else 4.5.dp.toPx(),
                center = p,
                style = Stroke(width = 2.2.dp.toPx())
            )
        }
    }
}
