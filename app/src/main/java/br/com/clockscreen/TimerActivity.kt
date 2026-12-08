package br.com.clockscreen

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class TimerActivity : AppCompatActivity() {
    private lateinit var display: SevenSegmentTimerView
    private lateinit var pickerRow: LinearLayout
    private lateinit var controls: LinearLayout
    private lateinit var status: TextView
    private lateinit var hourPicker: NumberPicker
    private lateinit var minutePicker: NumberPicker
    private lateinit var secondPicker: NumberPicker
    private var endAt = 0L
    private var pausedSeconds = 0L
    private var pendingStart: Long? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            if (endAt <= 0L) return
            val left = ((endAt - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
            display.setRemainingSeconds(left)
            if (left == 0L) {
                endAt = 0L
                status.text = getString(R.string.timer_finished_title)
                showControls(finished = true)
            } else handler.postDelayed(this, 250L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        buildUi()
        display.setModernStyle(
            getSharedPreferences("clock_settings", MODE_PRIVATE).getString("display_style", "classic") == "modern"
        )
        val savedEnd = getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE)
            .getLong(TimerAlarmReceiver.KEY_END_TIME, 0L)
        if (savedEnd > System.currentTimeMillis()) {
            endAt = savedEnd
            showRunning()
        } else {
            display.setRemainingSeconds(0L)
            showControls(finished = savedEnd != 0L)
            if (savedEnd != 0L) status.text = getString(R.string.timer_finished_title)
        }
        requestNotificationPermission()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 24, 18, 24)
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        display = SevenSegmentTimerView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        status = TextView(this).apply {
            text = getString(R.string.timer_choose_duration)
            setTextColor(0xFFAAAAAA.toInt())
            textSize = 16f
            gravity = Gravity.CENTER
        }
        pickerRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        hourPicker = makePicker(0, 99)
        minutePicker = makePicker(0, 59)
        secondPicker = makePicker(0, 59)
        addPicker(getString(R.string.timer_hours), hourPicker)
        addPicker(getString(R.string.timer_minutes), minutePicker)
        addPicker(getString(R.string.timer_seconds), secondPicker)
        controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        root.addView(display)
        root.addView(status, LinearLayout.LayoutParams(-1, 52))
        root.addView(pickerRow, LinearLayout.LayoutParams(-1, 142))
        root.addView(controls, LinearLayout.LayoutParams(-1, 64))
        setContentView(root)
        showControls()
    }

    private fun makePicker(min: Int, max: Int) = NumberPicker(this).apply {
        minValue = min
        maxValue = max
        wrapSelectorWheel = true
        setFormatter { String.format(java.util.Locale.ROOT, "%02d", it) }
        descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
    }

    private fun addPicker(label: String, picker: NumberPicker) {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        column.addView(picker, LinearLayout.LayoutParams(-1, 112))
        column.addView(TextView(this).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFFAAAAAA.toInt())
        })
        pickerRow.addView(column, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun actionButton(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        setOnClickListener { action() }
    }

    private fun showControls(finished: Boolean = false) {
        pickerRow.visibility = if (endAt > 0L || finished) View.GONE else View.VISIBLE
        controls.removeAllViews()
        when {
            endAt > 0L -> {
                controls.addView(actionButton(getString(R.string.timer_pause)) { pauseTimer() })
                controls.addView(actionButton(getString(R.string.timer_cancel)) { cancelTimer() })
            }
            pausedSeconds > 0L -> {
                controls.addView(actionButton(getString(R.string.timer_resume)) { scheduleOrRequest(pausedSeconds) })
                controls.addView(actionButton(getString(R.string.timer_cancel)) { cancelTimer() })
            }
            finished -> controls.addView(actionButton(getString(R.string.timer_back)) { finish() })
            else -> {
                controls.addView(actionButton(getString(R.string.timer_start)) { startTimer() })
                controls.addView(actionButton(getString(R.string.timer_back)) { finish() })
            }
        }
    }

    private fun startTimer() {
        val duration = hourPicker.value * 3600L + minutePicker.value * 60L + secondPicker.value
        if (duration <= 0L) {
            Toast.makeText(this, R.string.timer_invalid_duration, Toast.LENGTH_SHORT).show()
            return
        }
        scheduleOrRequest(duration)
    }

    private fun scheduleOrRequest(duration: Long) {
        val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            pendingStart = duration
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                pendingStart = null
                Toast.makeText(this, R.string.timer_exact_alarm_permission, Toast.LENGTH_LONG).show()
            }
            return
        }
        beginTimer(duration)
    }

    override fun onResume() {
        super.onResume()
        pendingStart?.let { duration ->
            val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                pendingStart = null
                beginTimer(duration)
            }
        }
        if (::display.isInitialized && endAt > 0L) {
            handler.removeCallbacks(tick)
            handler.post(tick)
        }
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun beginTimer(duration: Long) {
        endAt = System.currentTimeMillis() + duration * 1000L
        pausedSeconds = 0L
        getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE).edit()
            .putLong(TimerAlarmReceiver.KEY_END_TIME, endAt).apply()
        val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(endAt, null),
                TimerAlarmReceiver.pendingIntent(this)
            )
        } catch (_: SecurityException) {
            endAt = 0L
            getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE).edit()
                .remove(TimerAlarmReceiver.KEY_END_TIME).apply()
            Toast.makeText(this, R.string.timer_alarm_schedule_failed, Toast.LENGTH_LONG).show()
            return
        }
        status.text = getString(R.string.timer_running)
        showControls()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun showRunning() {
        status.text = getString(R.string.timer_running)
        pausedSeconds = 0L
        showControls()
        handler.post(tick)
    }

    private fun pauseTimer() {
        pausedSeconds = ((endAt - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
        endAt = 0L
        handler.removeCallbacks(tick)
        TimerAlarmReceiver.cancel(this)
        display.setRemainingSeconds(pausedSeconds)
        status.text = getString(R.string.timer_paused)
        showControls()
    }

    private fun cancelTimer() {
        handler.removeCallbacks(tick)
        TimerAlarmReceiver.cancel(this)
        endAt = 0L
        pausedSeconds = 0L
        display.setRemainingSeconds(0L)
        status.text = getString(R.string.timer_choose_duration)
        showControls()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }
}