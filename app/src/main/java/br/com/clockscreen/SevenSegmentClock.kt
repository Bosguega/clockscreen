package br.com.clockscreen

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withTranslation
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

class SevenSegmentClock @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class DisplayStyle { CLASSIC, MODERN }

    private var displayStyle = DisplayStyle.CLASSIC
    private var use24HourFormat = true
    private val renderer = SevenSegmentRenderer()
    private val calendar = Calendar.getInstance()
    private val digitsBuffer = CharArray(4)

    fun set24HourFormat(enabled: Boolean) {
        if (use24HourFormat != enabled) {
            use24HourFormat = enabled
            invalidate()
        }
    }

    fun setDisplayStyle(style: DisplayStyle) {
        if (displayStyle != style) {
            displayStyle = style
            invalidate()
        }
    }

    private val indicatorTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#660A00".toColorInt()
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    private val indicatorActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#FFFF1A1A".toColorInt()
        style = Paint.Style.FILL
    }

    private val indicatorInactivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#260A00".toColorInt()
        style = Paint.Style.FILL
    }

    private val paintLit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#FF0A00".toColorInt()
        style = Paint.Style.FILL
    }

    private val paintGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#33FF0A00".toColorInt()
        style = Paint.Style.FILL
    }

    private val paintDim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#0D0303".toColorInt()
        style = Paint.Style.FILL
    }

    private val handler = Handler(Looper.getMainLooper())
    private val maxOffsetPx = MAX_OFFSET_DP * resources.displayMetrics.density

    companion object {
        private const val BURN_IN_INTERVAL_MS = 30_000L
        private const val MAX_OFFSET_DP = 4f
        private const val ANIMATION_DURATION_MS = 800L
        private const val DIGIT_COUNT = 4
    }

    private val targetOffsets = MutableList(DIGIT_COUNT) { 0f to 0f }
    private val currentOffsets = MutableList(DIGIT_COUNT) { 0f to 0f }
    private var burnInAnimator: ValueAnimator? = null
    private var lastAnnouncedMinute = -1

    private val tickRunnable = object : Runnable {
        override fun run() {
            invalidate()
            handler.postDelayed(this, 1000L)
        }
    }

    private val burnInRunnable = object : Runnable {
        override fun run() {
            applyAntiBurnInShift()
            handler.postDelayed(this, BURN_IN_INTERVAL_MS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(burnInRunnable)
        handler.post(tickRunnable)
        handler.postDelayed(burnInRunnable, BURN_IN_INTERVAL_MS)
    }

    private fun applyAntiBurnInShift() {
        burnInAnimator?.cancel()

        val startOffsets = currentOffsets.toList()
        val newTargets = List(DIGIT_COUNT) {
            val randomDx = Random.nextFloat() * maxOffsetPx * 2f - maxOffsetPx
            val randomDy = Random.nextFloat() * maxOffsetPx * 2f - maxOffsetPx
            randomDx to randomDy
        }
        for (i in 0 until DIGIT_COUNT) {
            targetOffsets[i] = newTargets[i]
        }

        burnInAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ANIMATION_DURATION_MS
            interpolator = DecelerateInterpolator()

            addUpdateListener { anim ->
                val fraction = anim.animatedFraction
                for (i in 0 until DIGIT_COUNT) {
                    val startX = startOffsets[i].first
                    val startY = startOffsets[i].second
                    val targetX = newTargets[i].first
                    val targetY = newTargets[i].second
                    currentOffsets[i] = lerp(startX, targetX, fraction) to lerp(startY, targetY, fraction)
                }
                invalidate()
            }

            addListener(object : Animator.AnimatorListener {
                override fun onAnimationStart(anim: Animator) {}
                override fun onAnimationEnd(anim: Animator) {}
                override fun onAnimationRepeat(anim: Animator) {}
                override fun onAnimationCancel(anim: Animator) {
                    for (i in 0 until DIGIT_COUNT) {
                        currentOffsets[i] = newTargets[i]
                    }
                    invalidate()
                }
            })

            start()
        }
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        calendar.timeInMillis = System.currentTimeMillis()
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)
        val isAm = hour24 < 12
        val displayHour = if (use24HourFormat) hour24 else {
            val hour12 = hour24 % 12
            if (hour12 == 0) 12 else hour12
        }

        digitsBuffer[0] = ('0'.code + displayHour / 10).toChar()
        digitsBuffer[1] = ('0'.code + displayHour % 10).toChar()
        digitsBuffer[2] = ('0'.code + minute / 10).toChar()
        digitsBuffer[3] = ('0'.code + minute % 10).toChar()

        if (minute != lastAnnouncedMinute) {
            lastAnnouncedMinute = minute
            contentDescription = if (use24HourFormat) {
                String.format(Locale.ROOT, "%02d:%02d", displayHour, minute)
            } else {
                String.format(Locale.ROOT, "%02d:%02d %s", displayHour, minute, if (isAm) "AM" else "PM")
            }
        }

        val digitWidth = width / 7f
        val digitHeight = height * 0.85f
        val digitSize = minOf(digitWidth, digitHeight)

        val clockWidth = digitSize * 5.3f
        val indicatorWidth = if (use24HourFormat) 0f else digitSize * 0.82f
        val indicatorGap = if (use24HourFormat) 0f else digitSize * 0.18f
        val groupWidth = clockWidth + indicatorGap + indicatorWidth
        val startX = (width - groupWidth) / 2f
        val startY = (height - digitSize) / 2f
        val segmentThickness = digitSize * 0.12f
        val gap = segmentThickness * 0.5f
        val isModern = displayStyle == DisplayStyle.MODERN

        var xPos = startX
        for (i in 0 until DIGIT_COUNT) {
            val (dx, dy) = currentOffsets[i]
            canvas.withTranslation(dx, dy) {
                renderer.drawDigit(
                    canvas = this,
                    digit = digitsBuffer[i],
                    x = xPos,
                    y = startY,
                    width = digitSize,
                    height = digitSize,
                    thickness = segmentThickness,
                    gap = gap,
                    paintLit = paintLit,
                    paintGlow = paintGlow,
                    paintDim = paintDim,
                    modernStyle = isModern
                )
            }
            xPos += digitSize + digitSize * 0.3f
            if (i == 1) {
                drawColon(canvas, xPos, startY, digitSize, second % 2 == 0)
                xPos += digitSize * 0.4f
            }
        }

        if (!use24HourFormat) {
            drawAmPmIndicators(canvas, startX + clockWidth + indicatorGap, startY, digitSize, isAm)
        }
    }

    private fun drawAmPmIndicators(canvas: Canvas, x: Float, y: Float, size: Float, isAm: Boolean) {
        val textSize = size * 0.19f
        indicatorTextPaint.textSize = textSize
        val dotRadius = size * 0.045f
        val dotX = x + size * 0.04f
        val textX = dotX + dotRadius * 2.8f
        val amY = y + size * 0.39f
        val pmY = y + size * 0.66f

        canvas.drawText("AM", textX, amY + textSize * 0.32f, indicatorTextPaint)
        canvas.drawCircle(
            dotX + dotRadius, amY, dotRadius,
            if (isAm) indicatorActivePaint else indicatorInactivePaint
        )

        canvas.drawText("PM", textX, pmY + textSize * 0.32f, indicatorTextPaint)
        canvas.drawCircle(
            dotX + dotRadius, pmY, dotRadius,
            if (isAm) indicatorInactivePaint else indicatorActivePaint
        )
    }

    private fun drawColon(canvas: Canvas, x: Float, y: Float, size: Float, visible: Boolean) {
        val dotSize = size * 0.12f
        val spacing = size * 0.25f
        val colonX = x + size * 0.1f
        val centerY = y + size / 2f
        val paint = if (visible) paintLit else paintDim

        if (displayStyle == DisplayStyle.CLASSIC) {
            canvas.drawRect(colonX, centerY - spacing - dotSize / 2, colonX + dotSize, centerY - spacing + dotSize / 2, paint)
            canvas.drawRect(colonX, centerY + spacing - dotSize / 2, colonX + dotSize, centerY + spacing + dotSize / 2, paint)
        } else {
            canvas.drawCircle(colonX + dotSize / 2f, centerY - spacing, dotSize / 2f, paint)
            canvas.drawCircle(colonX + dotSize / 2f, centerY + spacing, dotSize / 2f, paint)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacksAndMessages(null)
        burnInAnimator?.cancel()
        burnInAnimator = null
    }
}
