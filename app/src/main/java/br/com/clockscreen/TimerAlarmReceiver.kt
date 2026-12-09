package br.com.clockscreen

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STOP) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_END_TIME).apply()
            return
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_END_TIME).apply()
        createChannel(context)
        val openIntent = PendingIntent.getActivity(
            context, 20, Intent(context, TimerActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getBroadcast(
            context, 21, Intent(context, TimerAlarmReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.timer_finished_title))
            .setContentText(context.getString(R.string.timer_finished_message))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(openIntent)
            .setAutoCancel(false)
            .addAction(android.R.drawable.ic_media_pause, context.getString(R.string.timer_stop_alarm), stopIntent)
            .build().apply {
                flags = flags or Notification.FLAG_INSISTENT
            }
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notification permission may have been denied; do not crash the receiver.
        }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val channel = NotificationChannel(CHANNEL_ID,
            context.getString(R.string.timer_notification_channel), NotificationManager.IMPORTANCE_HIGH).apply {
            description = context.getString(R.string.timer_notification_description)
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), attributes)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val PREFS = "timer_settings"
        const val KEY_END_TIME = "end_time_ms"
        const val CHANNEL_ID = "countdown_timer"
        const val NOTIFICATION_ID = 3107
        const val ACTION_STOP = "br.com.clockscreen.STOP_TIMER_ALARM"

        fun pendingIntent(context: Context) = PendingIntent.getBroadcast(
            context, 19, Intent(context, TimerAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun dismissNotification(context: Context) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }

        fun cancel(context: Context) {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarm.cancel(pendingIntent(context))
            dismissNotification(context)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_END_TIME).apply()
        }
    }
}