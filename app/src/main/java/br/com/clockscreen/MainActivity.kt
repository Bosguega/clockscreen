package br.com.clockscreen

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import br.com.clockscreen.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyTimeFormat()

        binding.btnTimer.setOnClickListener {
            startActivity(Intent(this, TimerActivity::class.java))
        }
        binding.btnScreenSaver.setOnClickListener {
            startActivity(Intent(this, ScreenSaverActivity::class.java))
        }
        binding.btnDisplayStyle.setOnClickListener {
            val selectedIndex = if (ClockPreferences.isModernStyle(this)) 1 else 0
            val styles = arrayOf(
                getString(R.string.display_style_classic),
                getString(R.string.display_style_modern)
            )
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.display_style_title)
                .setSingleChoiceItems(styles, selectedIndex) { dialog, which ->
                    ClockPreferences.setModernStyle(this, which == 1)
                    dialog.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        binding.btnTimeFormat.setOnClickListener {
            val use24HourFormat = ClockPreferences.use24HourFormat(this)
            val formats = arrayOf(
                getString(R.string.time_format_24_hour),
                getString(R.string.time_format_12_hour)
            )
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.time_format_title)
                .setSingleChoiceItems(formats, if (use24HourFormat) 0 else 1) { dialog, which ->
                    ClockPreferences.set24HourFormat(this, which == 0)
                    applyTimeFormat()
                    dialog.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        applyTimeFormat()
    }

    private fun applyTimeFormat() {
        val pattern = if (ClockPreferences.use24HourFormat(this)) "HH:mm:ss" else "hh:mm:ss a"
        binding.textClock.format24Hour = pattern
        binding.textClock.format12Hour = pattern
    }
}
