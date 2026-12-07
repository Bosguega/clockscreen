package br.com.clockscreen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

/** Six-digit red LED display for the countdown timer. */
class SevenSegmentTimerView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    private var remainingSeconds = 0L
    private var modernStyle = false

    fun setModernStyle(enabled: Boolean) {
        modernStyle = enabled
        invalidate()
    }
    private val lit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 28, 18)
        style = Paint.Style.FILL
        setShadowLayer(12f, 0f, 0f, Color.rgb(255, 20, 10))
    }
    private val dim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(35, 10, 8)
        style = Paint.Style.FILL
    }
    private val segments = mapOf(
        '0' to "abcdef", '1' to "bc", '2' to "abged", '3' to "abgcd",
        '4' to "fgbc", '5' to "afgcd", '6' to "afgecd",
        '7' to "abc", '8' to "abcdefg", '9' to "abfgcd"
    )

    fun setRemainingSeconds(value: Long) {
        remainingSeconds = value.coerceAtLeast(0L)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val hours = remainingSeconds / 3600
        val minutes = (remainingSeconds % 3600) / 60
        val seconds = remainingSeconds % 60
        val digits = String.format(java.util.Locale.ROOT, "%02d%02d%02d", hours, minutes, seconds)
        val heightUnit = minOf(width / 7.6f, height * 0.78f)
        val thickness = heightUnit * 0.105f
        val gap = thickness * 0.55f
        val digitWidth = heightUnit * 0.62f
        val spacing = heightUnit * 0.16f
        val colonWidth = heightUnit * 0.30f
        val totalWidth = digitWidth * 6 + spacing * 3 + colonWidth * 2
        var x = (width - totalWidth) / 2f
        val y = (height - heightUnit) / 2f

        digits.forEachIndexed { index, char ->
            drawDigit(canvas, char, x, y, digitWidth, heightUnit, thickness, gap)
            x += digitWidth + spacing
            if (index == 1 || index == 3) {
                val radius = thickness * 0.48f
                val cx = x + colonWidth * 0.25f
                canvas.drawCircle(cx, y + heightUnit * 0.34f, radius, lit)
                canvas.drawCircle(cx, y + heightUnit * 0.68f, radius, lit)
                x += colonWidth - spacing
            }
        }
    }

    private fun drawDigit(canvas: Canvas, value: Char, x: Float, y: Float, w: Float,
                          h: Float, t: Float, g: Float) {
        val rects = mapOf(
            'a' to floatArrayOf(x + g, y, x + w - g, y + t),
            'b' to floatArrayOf(x + w - t, y + g, x + w, y + h / 2 - g),
            'c' to floatArrayOf(x + w - t, y + h / 2 + g, x + w, y + h - g),
            'd' to floatArrayOf(x + g, y + h - t, x + w - g, y + h),
            'e' to floatArrayOf(x, y + h / 2 + g, x + t, y + h - g),
            'f' to floatArrayOf(x, y + g, x + t, y + h / 2 - g),
            'g' to floatArrayOf(x + g, y + h / 2 - t / 2, x + w - g, y + h / 2 + t / 2)
        )
        val active = segments[value] ?: ""
        rects.forEach { (key, rect) ->
            val paint = if (key in active) lit else dim
            if (!modernStyle) {
                canvas.drawRect(rect[0], rect[1], rect[2], rect[3], paint)
            } else {
                val cut = minOf(rect[2] - rect[0], rect[3] - rect[1]) * 0.42f
                val path = Path().apply {
                    moveTo(rect[0] + cut, rect[1])
                    lineTo(rect[2] - cut, rect[1])
                    lineTo(rect[2], (rect[1] + rect[3]) / 2f)
                    lineTo(rect[2] - cut, rect[3])
                    lineTo(rect[0] + cut, rect[3])
                    lineTo(rect[0], (rect[1] + rect[3]) / 2f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
        }
    }
}