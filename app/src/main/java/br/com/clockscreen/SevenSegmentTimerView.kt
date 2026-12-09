package br.com.clockscreen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.toColorInt
import java.util.Locale

/** Six-digit red LED display for the countdown timer. */
class SevenSegmentTimerView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {
    private var remainingSeconds = 0L
    private var modernStyle = false
    private val renderer = SevenSegmentRenderer()
    private val digitsBuffer = CharArray(6)

    fun setModernStyle(enabled: Boolean) {
        if (modernStyle != enabled) {
            modernStyle = enabled
            invalidate()
        }
    }

    private val lit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#FF1C12".toColorInt()
        style = Paint.Style.FILL
    }

    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#33FF140A".toColorInt()
        style = Paint.Style.FILL
    }

    private val dim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#230A08".toColorInt()
        style = Paint.Style.FILL
    }

    fun setRemainingSeconds(value: Long) {
        val clamped = value.coerceAtLeast(0L)
        if (remainingSeconds != clamped) {
            remainingSeconds = clamped
            val hours = clamped / 3600
            val minutes = (clamped % 3600) / 60
            val seconds = clamped % 60
            contentDescription = String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val hours = (remainingSeconds / 3600).toInt().coerceAtMost(99)
        val minutes = ((remainingSeconds % 3600) / 60).toInt()
        val seconds = (remainingSeconds % 60).toInt()

        digitsBuffer[0] = ('0'.code + hours / 10).toChar()
        digitsBuffer[1] = ('0'.code + hours % 10).toChar()
        digitsBuffer[2] = ('0'.code + minutes / 10).toChar()
        digitsBuffer[3] = ('0'.code + minutes % 10).toChar()
        digitsBuffer[4] = ('0'.code + seconds / 10).toChar()
        digitsBuffer[5] = ('0'.code + seconds % 10).toChar()

        val heightUnit = minOf(width / 7.6f, height * 0.78f)
        val thickness = heightUnit * 0.105f
        val gap = thickness * 0.55f
        val digitWidth = heightUnit * 0.62f
        val spacing = heightUnit * 0.16f
        val colonWidth = heightUnit * 0.30f
        val totalWidth = digitWidth * 6 + spacing * 3 + colonWidth * 2
        var x = (width - totalWidth) / 2f
        val y = (height - heightUnit) / 2f

        for (index in 0 until 6) {
            renderer.drawDigit(
                canvas = canvas,
                digit = digitsBuffer[index],
                x = x,
                y = y,
                width = digitWidth,
                height = heightUnit,
                thickness = thickness,
                gap = gap,
                paintLit = lit,
                paintGlow = glow,
                paintDim = dim,
                modernStyle = modernStyle
            )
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
}
