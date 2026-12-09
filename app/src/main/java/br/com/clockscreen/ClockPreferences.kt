package br.com.clockscreen

import android.content.Context

internal object ClockPreferences {
    private const val PREFS_NAME = "clock_settings"
    private const val KEY_DISPLAY_STYLE = "display_style"
    private const val KEY_USE_24_HOUR = "use_24_hour_format"

    const val STYLE_CLASSIC = "classic"
    const val STYLE_MODERN = "modern"

    fun isModernStyle(context: Context): Boolean =
        prefs(context).getString(KEY_DISPLAY_STYLE, STYLE_CLASSIC) == STYLE_MODERN

    fun setModernStyle(context: Context, modern: Boolean) {
        prefs(context).edit()
            .putString(KEY_DISPLAY_STYLE, if (modern) STYLE_MODERN else STYLE_CLASSIC)
            .apply()
    }

    fun use24HourFormat(context: Context): Boolean =
        prefs(context).getBoolean(KEY_USE_24_HOUR, true)

    fun set24HourFormat(context: Context, use24Hour: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_USE_24_HOUR, use24Hour)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
