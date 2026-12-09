package br.com.clockscreen

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/**
 * Shared zero-allocation renderer for seven-segment LED digits.
 */
internal class SevenSegmentRenderer {

    private val segmentPath = Path()

    fun drawDigit(
        canvas: Canvas,
        digit: Char,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        thickness: Float,
        gap: Float,
        paintLit: Paint,
        paintGlow: Paint?,
        paintDim: Paint,
        modernStyle: Boolean
    ) {
        val index = digit - '0'
        if (index !in 0..9) return
        val mask = DIGIT_MASKS[index]
        val halfH = height / 2f
        val halfT = thickness / 2f

        for (seg in 0 until SEGMENT_COUNT) {
            val left: Float
            val top: Float
            val right: Float
            val bottom: Float
            when (seg) {
                0 -> { // a (top)
                    left = x + gap
                    top = y
                    right = x + width - gap
                    bottom = y + thickness
                }
                1 -> { // b (top-right)
                    left = x + width - thickness
                    top = y + gap
                    right = x + width
                    bottom = y + halfH - gap
                }
                2 -> { // c (bottom-right)
                    left = x + width - thickness
                    top = y + halfH + gap
                    right = x + width
                    bottom = y + height - gap
                }
                3 -> { // d (bottom)
                    left = x + gap
                    top = y + height - thickness
                    right = x + width - gap
                    bottom = y + height
                }
                4 -> { // e (bottom-left)
                    left = x
                    top = y + halfH + gap
                    right = x + thickness
                    bottom = y + height - gap
                }
                5 -> { // f (top-left)
                    left = x
                    top = y + gap
                    right = x + thickness
                    bottom = y + halfH - gap
                }
                else -> { // g (middle)
                    left = x + gap
                    top = y + halfH - halfT
                    right = x + width - gap
                    bottom = y + halfH + halfT
                }
            }

            val isActive = (mask and (1 shl seg)) != 0
            if (isActive) {
                if (paintGlow != null) {
                    drawSegment(canvas, left - gap, top - gap, right + gap, bottom + gap, paintGlow, modernStyle)
                }
                drawSegment(canvas, left, top, right, bottom, paintLit, modernStyle)
            } else {
                drawSegment(canvas, left, top, right, bottom, paintDim, modernStyle)
            }
        }
    }

    private fun drawSegment(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        paint: Paint,
        modernStyle: Boolean
    ) {
        if (!modernStyle) {
            canvas.drawRect(left, top, right, bottom, paint)
            return
        }

        val cut = minOf(right - left, bottom - top) * 0.42f
        val midY = (top + bottom) / 2f
        segmentPath.rewind()
        segmentPath.moveTo(left + cut, top)
        segmentPath.lineTo(right - cut, top)
        segmentPath.lineTo(right, midY)
        segmentPath.lineTo(right - cut, bottom)
        segmentPath.lineTo(left + cut, bottom)
        segmentPath.lineTo(left, midY)
        segmentPath.close()
        canvas.drawPath(segmentPath, paint)
    }

    companion object {
        private const val SEGMENT_COUNT = 7

        // Bit order: bit 0=a, 1=b, 2=c, 3=d, 4=e, 5=f, 6=g
        private val DIGIT_MASKS = intArrayOf(
            0b0111111, // 0: a b c d e f
            0b0000110, // 1: b c
            0b1011011, // 2: a b d e g
            0b1001111, // 3: a b c d g
            0b1100110, // 4: b c f g
            0b1101101, // 5: a c d f g
            0b1111101, // 6: a c d e f g
            0b0000111, // 7: a b c
            0b1111111, // 8: a b c d e f g
            0b1101111  // 9: a b c d f g
        )
    }
}
