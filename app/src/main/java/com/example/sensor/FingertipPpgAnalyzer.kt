package com.example.sensor

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.sqrt

data class PpgSignalSnapshot(
    val fingerDetected: Boolean = false,
    val liveBpm: Int? = null,
    val hrvRmssdMs: Int? = null,
    val signalQualityPercent: Int = 0,
    val elapsedSeconds: Int = 0,
    val waveform: List<Float> = emptyList(),
    val redIntensity: Float = 0f,
    val redGreenRatio: Float = 0f
)

/**
 * Real-time CameraX YUV_420_888 Photoplethysmography (PPG) analyzer.
 * Computes center-ROI RGB averages, detects fingertip contact with rear camera & flash,
 * detrends the arterial pulse wave, and extracts BPM + RMSSD HRV from systolic peaks.
 */
class FingertipPpgAnalyzer(
    private val onSnapshot: (PpgSignalSnapshot) -> Unit
) : ImageAnalysis.Analyzer {

    private data class Sample(val timeMs: Long, val redValue: Double)

    private val buffer = CopyOnWriteArrayList<Sample>()
    private var scanStartMs: Long = 0L
    private var lastEmitMs: Long = 0L

    fun reset() {
        buffer.clear()
        scanStartMs = 0L
        lastEmitMs = 0L
        onSnapshot(PpgSignalSnapshot())
    }

    override fun analyze(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            if (scanStartMs == 0L) scanStartMs = now

            val (avgRed, avgGreen) = computeCenterRoiRedGreen(image)
            val ratio = if (avgGreen > 1f) avgRed / avgGreen else 0f
            val fingerDetected = avgRed > 125f && ratio > 1.30f

            if (fingerDetected) {
                buffer.add(Sample(now, avgRed.toDouble()))
                // Retain last 12 seconds of samples (~360 frames at 30fps)
                val cutoff = now - 12_000L
                while (buffer.isNotEmpty() && buffer.first().timeMs < cutoff) {
                    buffer.removeAt(0)
                }
            } else {
                // Keep a short tail if finger lifted momentarily, clear if gone >1.5s
                val cutoff = now - 1_500L
                while (buffer.isNotEmpty() && buffer.first().timeMs < cutoff) {
                    buffer.removeAt(0)
                }
            }

            if (now - lastEmitMs >= 100L) {
                lastEmitMs = now
                val snapshot = processSignal(
                    now = now,
                    fingerDetected = fingerDetected,
                    avgRed = avgRed,
                    ratio = ratio
                )
                onSnapshot(snapshot)
            }
        } finally {
            image.close()
        }
    }

    private fun computeCenterRoiRedGreen(image: ImageProxy): Pair<Float, Float> {
        val planes = image.planes
        if (planes.size < 3) return 0f to 0f

        val yPlane = planes[0]
        val uPlane = planes[1]
        val vPlane = planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val width = image.width
        val height = image.height
        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uvRowStride = uPlane.rowStride
        val uvPixelStride = uPlane.pixelStride

        val startX = (width * 0.30f).toInt()
        val endX = (width * 0.70f).toInt()
        val startY = (height * 0.30f).toInt()
        val endY = (height * 0.70f).toInt()

        var redSum = 0.0
        var greenSum = 0.0
        var count = 0

        val step = 4
        var y = startY
        while (y < endY) {
            var x = startX
            while (x < endX) {
                val yIdx = y * yRowStride + x * yPixelStride
                val uvIdx = (y / 2) * uvRowStride + (x / 2) * uvPixelStride

                if (yIdx < yBuffer.limit() && uvIdx < uBuffer.limit() && uvIdx < vBuffer.limit()) {
                    val yVal = (yBuffer.get(yIdx).toInt() and 0xFF).toDouble()
                    val uVal = (uBuffer.get(uvIdx).toInt() and 0xFF) - 128.0
                    val vVal = (vBuffer.get(uvIdx).toInt() and 0xFF) - 128.0

                    val r = (yVal + 1.402 * vVal).coerceIn(0.0, 255.0)
                    val g = (yVal - 0.344136 * uVal - 0.714136 * vVal).coerceIn(0.0, 255.0)

                    redSum += r
                    greenSum += g
                    count++
                }
                x += step
            }
            y += step
        }

        if (count == 0) return 0f to 0f
        return (redSum / count).toFloat() to (greenSum / count).toFloat()
    }

    private fun processSignal(
        now: Long,
        fingerDetected: Boolean,
        avgRed: Float,
        ratio: Float
    ): PpgSignalSnapshot {
        val elapsedSec = ((now - scanStartMs) / 1000L).toInt().coerceAtLeast(0)
        val samples = buffer.toList()
        if (!fingerDetected || samples.size < 20) {
            return PpgSignalSnapshot(
                fingerDetected = fingerDetected,
                liveBpm = null,
                hrvRmssdMs = null,
                signalQualityPercent = if (fingerDetected) 15 else 0,
                elapsedSeconds = elapsedSec,
                waveform = emptyList(),
                redIntensity = avgRed,
                redGreenRatio = ratio
            )
        }

        // Detrend using a ~0.6s moving baseline window
        val windowRadius = 8
        val detrended = DoubleArray(samples.size)
        for (i in samples.indices) {
            val from = (i - windowRadius).coerceAtLeast(0)
            val to = (i + windowRadius).coerceAtMost(samples.lastIndex)
            var sum = 0.0
            for (j in from..to) sum += samples[j].redValue
            val mean = sum / (to - from + 1)
            // Invert PPG because systolic blood volume peak absorbs more light (lower reflection)
            detrended[i] = mean - samples[i].redValue
        }

        // 3-tap smoothing
        val smoothed = DoubleArray(detrended.size)
        for (i in detrended.indices) {
            val prev = detrended[(i - 1).coerceAtLeast(0)]
            val curr = detrended[i]
            val next = detrended[(i + 1).coerceAtMost(detrended.lastIndex)]
            smoothed[i] = (prev + 2.0 * curr + next) / 4.0
        }

        val maxAbs = smoothed.maxOfOrNull { abs(it) }?.coerceAtLeast(1e-4) ?: 1.0
        val normalizedWave = smoothed.takeLast(90).map { (it / maxAbs).toFloat().coerceIn(-1f, 1f) }

        // Peak detection for BPM & HRV
        val peakTimes = mutableListOf<Long>()
        val threshold = maxAbs * 0.25
        var lastPeakTime = 0L
        for (i in 2 until smoothed.size - 2) {
            val v = smoothed[i]
            if (v > threshold &&
                v >= smoothed[i - 1] && v > smoothed[i + 1] &&
                v >= smoothed[i - 2] && v >= smoothed[i + 2]
            ) {
                val t = samples[i].timeMs
                if (lastPeakTime == 0L || (t - lastPeakTime) in 330L..1500L) {
                    if (lastPeakTime == 0L || t - lastPeakTime >= 330L) {
                        peakTimes.add(t)
                        lastPeakTime = t
                    }
                } else if (t - lastPeakTime > 1500L) {
                    peakTimes.add(t)
                    lastPeakTime = t
                }
            }
        }

        val ibis = mutableListOf<Long>()
        for (i in 1 until peakTimes.size) {
            val diff = peakTimes[i] - peakTimes[i - 1]
            if (diff in 330L..1500L) {
                ibis.add(diff)
            }
        }

        val bpm: Int? = if (ibis.size >= 3) {
            val avgIbi = ibis.average()
            (60_000.0 / avgIbi).toInt().coerceIn(40, 180)
        } else {
            null
        }

        val rmssd: Int? = if (ibis.size >= 4) {
            var sqDiffSum = 0.0
            for (i in 1 until ibis.size) {
                val d = (ibis[i] - ibis[i - 1]).toDouble()
                sqDiffSum += d * d
            }
            sqrt(sqDiffSum / (ibis.size - 1)).toInt().coerceIn(5, 200)
        } else {
            null
        }

        val quality = when {
            bpm != null && ibis.size >= 5 -> 92
            bpm != null -> 74
            samples.size >= 40 -> 48
            else -> 25
        }

        return PpgSignalSnapshot(
            fingerDetected = true,
            liveBpm = bpm,
            hrvRmssdMs = rmssd,
            signalQualityPercent = quality,
            elapsedSeconds = elapsedSec,
            waveform = normalizedWave,
            redIntensity = avgRed,
            redGreenRatio = ratio
        )
    }
}
