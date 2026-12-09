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
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import br.com.clockscreen.databinding.ActivityTimerBinding
import com.google.android.material.button.MaterialButton
import java.util.Locale

class TimerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTimerBinding
    private var endAt = 0L
    private var pausedSeconds = 0L
    private var pendingStart: Long? = null
    private val handler = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            if (endAt <= 0L) return
            val left = ((endAt - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
            binding.timerDisplay.setRemainingSeconds(left)
            if (left == 0L) {
                endAt = 0L
                getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE)
                    .edit()
                    .remove(TimerAlarmReceiver.KEY_END_TIME)
                    .apply()
                binding.tvTimerStatus.text = getString(R.string.timer_finished_title)
                showControls(finished = true)
            } else {
                handler.postDelayed(this, 250L)
            }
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

        binding = ActivityTimerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupPicker(binding.pickerHours, 0, 99)
        setupPicker(binding.pickerMinutes, 0, 59)
        setupPicker(binding.pickerSeconds, 0, 59)

        binding.timerDisplay.setModernStyle(ClockPreferences.isModernStyle(this))

        if (savedInstanceState != null) {
            pausedSeconds = savedInstanceState.getLong(KEY_PAUSED_SECONDS, 0L)
        }

        val savedEnd = getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE)
            .getLong(TimerAlarmReceiver.KEY_END_TIME, 0L)

        when {
            savedEnd > System.currentTimeMillis() -> {
                endAt = savedEnd
                showRunning()
            }
            pausedSeconds > 0L -> {
                binding.timerDisplay.setRemainingSeconds(pausedSeconds)
                binding.tvTimerStatus.text = getString(R.string.timer_paused)
                showControls()
            }
            savedEnd != 0L -> {
                getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE)
                    .edit()
                    .remove(TimerAlarmReceiver.KEY_END_TIME)
                    .apply()
                binding.timerDisplay.setRemainingSeconds(0L)
                binding.tvTimerStatus.text = getString(R.string.timer_finished_title)
                showControls(finished = true)
            }
            else -> {
                binding.timerDisplay.setRemainingSeconds(0L)
                showControls()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_PAUSED_SECONDS, pausedSeconds)
    }

    private fun setupPicker(picker: NumberPicker, min: Int, max: Int) {
        picker.minValue = min
        picker.maxValue = max
        picker.wrapSelectorWheel = true
        picker.setFormatter { String.format(Locale.ROOT, "%02d", it) }
        picker.descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
    }

    private fun actionButton(text: String, action: () -> Unit): MaterialButton {
        val marginHorizontal = (6 * resources.displayMetrics.density).toInt()
        return MaterialButton(this).apply {
            this.text = text
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(marginHorizontal, 0, marginHorizontal, 0)
            }
            setOnClickListener { action() }
        }
    }

    private fun showControls(finished: Boolean = false) {
        val hidePickers = endAt > 0L || pausedSeconds > 0L || finished
        binding.pickerRow.visibility = if (hidePickers) View.GONE else View.VISIBLE
        binding.controlsRow.removeAllViews()
        when {
            endAt > 0L -> {
                binding.controlsRow.addView(actionButton(getString(R.string.timer_pause)) { pauseTimer() })
                binding.controlsRow.addView(actionButton(getString(R.string.timer_cancel)) { cancelTimer() })
            }
            pausedSeconds > 0L -> {
                binding.controlsRow.addView(actionButton(getString(R.string.timer_resume)) { scheduleOrRequest(pausedSeconds) })
                binding.controlsRow.addView(actionButton(getString(R.string.timer_cancel)) { cancelTimer() })
            }
            finished -> {
                binding.controlsRow.addView(actionButton(getString(R.string.timer_new)) { resetToSetup() })
                binding.controlsRow.addView(actionButton(getString(R.string.timer_back)) { finish() })
            }
            else -> {
                binding.controlsRow.addView(actionButton(getString(R.string.timer_start)) { startTimer() })
                binding.controlsRow.addView(actionButton(getString(R.string.timer_back)) { finish() })
            }
        }
    }

    private fun startTimer() {
        val duration = binding.pickerHours.value * 3600L +
            binding.pickerMinutes.value * 60L +
            binding.pickerSeconds.value
        if (duration <= 0L) {
            Toast.makeText(this, R.string.timer_invalid_duration, Toast.LENGTH_SHORT).show()
            return
        }
        requestNotificationPermissionIfNeeded()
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
        TimerAlarmReceiver.dismissNotification(this)
        pendingStart?.let { duration ->
            val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                pendingStart = null
                beginTimer(duration)
            }
        }
        if (endAt > 0L) {
            handler.removeCallbacks(tick)
            handler.post(tick)
        }
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun beginTimer(duration: Long) {
        endAt = System.currentTimeMillis() + duration * 1000L
        pausedSeconds = 0L
        getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE).edit()
            .putLong(TimerAlarmReceiver.KEY_END_TIME, endAt)
            .apply()
        val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(endAt, null),
                TimerAlarmReceiver.pendingIntent(this)
            )
        } catch (_: SecurityException) {
            endAt = 0L
            getSharedPreferences(TimerAlarmReceiver.PREFS, MODE_PRIVATE).edit()
                .remove(TimerAlarmReceiver.KEY_END_TIME)
                .apply()
            Toast.makeText(this, R.string.timer_alarm_schedule_failed, Toast.LENGTH_LONG).show()
            return
        }
        binding.tvTimerStatus.text = getString(R.string.timer_running)
        showControls()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun showRunning() {
        binding.tvTimerStatus.text = getString(R.string.timer_running)
        pausedSeconds = 0L
        showControls()
        handler.post(tick)
    }

    private fun pauseTimer() {
        pausedSeconds = ((endAt - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
        endAt = 0L
        handler.removeCallbacks(tick)
        TimerAlarmReceiver.cancel(this)
        binding.timerDisplay.setRemainingSeconds(pausedSeconds)
        binding.tvTimerStatus.text = getString(R.string.timer_paused)
        showControls()
    }

    private fun cancelTimer() {
        handler.removeCallbacks(tick)
        TimerAlarmReceiver.cancel(this)
        resetToSetup()
    }

    private fun resetToSetup() {
        TimerAlarmReceiver.dismissNotification(this)
        endAt = 0L
        pausedSeconds = 0L
        binding.timerDisplay.setRemainingSeconds(0L)
        binding.tvTimerStatus.text = getString(R.string.timer_choose_duration)
        showControls()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    companion object {
        private const val KEY_PAUSED_SECONDS = "paused_seconds"
    }
}
