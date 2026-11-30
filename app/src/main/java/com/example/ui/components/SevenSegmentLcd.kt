package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders a 3-digit classic 7-segment LCD readout with dim ghost segments for leading zeros,
 * matching clinical digital blood pressure monitors.
 */
@Composable
fun SevenSegmentDisplay(
    value: Int,
    digits: Int = 3,
    activeColor: Color = Color(0xFF0E1810),
    ghostColor: Color = Color(0xFF0E1810).copy(alpha = 0.11f),
    digitWidth: Dp = 20.dp,
    digitHeight: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0, 999)
    val text = clamped.toString()
    val padded = text.padStart(digits, ' ')

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        padded.forEach { ch ->
            SevenSegmentDigit(
                digitChar = ch,
                activeColor = activeColor,
                ghostColor = ghostColor,
                modifier = Modifier
                    .width(digitWidth)
                    .height(digitHeight)
            )
        }
    }
}

@Composable
private fun SevenSegmentDigit(
    digitChar: Char,
    activeColor: Color,
    ghostColor: Color,
    modifier: Modifier = Modifier
) {
    // Segments: a(top), b(top-right), c(bottom-right), d(bottom), e(bottom-left), f(top-left), g(middle)
    val activeMask = when (digitChar) {
        '0' -> booleanArrayOf(true, true, true, true, true, true, false)
        '1' -> booleanArrayOf(false, true, true, false, false, false, false)
        '2' -> booleanArrayOf(true, true, false, true, true, false, true)
        '3' -> booleanArrayOf(true, true, true, true, false, false, true)
        '4' -> booleanArrayOf(false, true, true, false, false, true, true)
        '5' -> booleanArrayOf(true, false, true, true, false, true, true)
        '6' -> booleanArrayOf(true, false, true, true, true, true, true)
        '7' -> booleanArrayOf(true, true, true, false, false, false, false)
        '8' -> booleanArrayOf(true, true, true, true, true, true, true)
        '9' -> booleanArrayOf(true, true, true, true, false, true, true)
        '-' -> booleanArrayOf(false, false, false, false, false, false, true)
        else -> booleanArrayOf(false, false, false, false, false, false, false)
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = (w * 0.21f).coerceAtLeast(2.5f) // segment thickness
        val gap = t * 0.22f
        val midY = h / 2f

        fun drawHorizontalSegment(yCenter: Float, color: Color) {
            val halfT = t / 2f
            val xLeft = gap + halfT
            val xRight = w - gap - halfT
            if (xRight <= xLeft) return
            val path = Path().apply {
                moveTo(xLeft - halfT * 0.6f, yCenter)
                lineTo(xLeft, yCenter - halfT)
                lineTo(xRight, yCenter - halfT)
                lineTo(xRight + halfT * 0.6f, yCenter)
                lineTo(xRight, yCenter + halfT)
                lineTo(xLeft, yCenter + halfT)
                close()
            }
            drawPath(path, color = color)
        }

        fun drawVerticalSegment(xCenter: Float, yTop: Float, yBottom: Float, color: Color) {
            val halfT = t / 2f
            val top = yTop + gap + halfT * 0.5f
            val bottom = yBottom - gap - halfT * 0.5f
            if (bottom <= top) return
            val path = Path().apply {
                moveTo(xCenter, top - halfT * 0.5f)
                lineTo(xCenter + halfT, top)
                lineTo(xCenter + halfT, bottom)
                lineTo(xCenter, bottom + halfT * 0.5f)
                lineTo(xCenter - halfT, bottom)
                lineTo(xCenter - halfT, top)
                close()
            }
            drawPath(path, color = color)
        }

        // Slight italic tilt matching digital LCDs
        val xLeft = t * 0.55f
        val xRight = w - t * 0.55f

        drawHorizontalSegment(t * 0.55f, if (activeMask[0]) activeColor else ghostColor)
        drawVerticalSegment(xRight, t * 0.55f, midY, if (activeMask[1]) activeColor else ghostColor)
        drawVerticalSegment(xRight, midY, h - t * 0.55f, if (activeMask[2]) activeColor else ghostColor)
        drawHorizontalSegment(h - t * 0.55f, if (activeMask[3]) activeColor else ghostColor)
        drawVerticalSegment(xLeft, midY, h - t * 0.55f, if (activeMask[4]) activeColor else ghostColor)
        drawVerticalSegment(xLeft, t * 0.55f, midY, if (activeMask[5]) activeColor else ghostColor)
        drawHorizontalSegment(midY, if (activeMask[6]) activeColor else ghostColor)
    }
}
