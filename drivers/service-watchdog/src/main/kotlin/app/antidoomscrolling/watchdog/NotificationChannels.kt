package app.antidoomscrolling.watchdog

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
    const val STATUS = "guard_status"
    const val WARNINGS = "guard_warnings"
    const val DEGRADED = "guard_degraded"
    const val WINDOW = "guard_window"

    fun ensureAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                STATUS,
                context.getString(R.string.channel_status_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
            NotificationChannel(
                WARNINGS,
                context.getString(R.string.channel_warnings_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
            NotificationChannel(
                DEGRADED,
                context.getString(R.string.channel_degraded_name),
                NotificationManager.IMPORTANCE_HIGH,
            ),
            NotificationChannel(
                WINDOW,
                context.getString(R.string.channel_window_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        manager.createNotificationChannels(channels)
    }
}
