package app.antidoomscrolling.watchdog

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import app.antidoomscrolling.application.ports.Notifier
import app.antidoomscrolling.common.engine.NotificationKind

class NotifierImpl(
    private val context: Context,
) : Notifier {
    private val manager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    override fun notify(kind: NotificationKind) {
        NotificationChannels.ensureAll(context)
        val notificationManager = manager ?: return
        val (id, channelId, textRes) = when (kind) {
            NotificationKind.STATUS_UPDATED -> Triple(
                ID_STATUS,
                NotificationChannels.STATUS,
                R.string.notif_status_body,
            )
            NotificationKind.LIMIT_WARNING_5M -> Triple(
                ID_WARNING,
                NotificationChannels.WARNINGS,
                R.string.notif_warning_5m,
            )
            NotificationKind.LIMIT_WARNING_1M -> Triple(
                ID_WARNING,
                NotificationChannels.WARNINGS,
                R.string.notif_warning_1m,
            )
            NotificationKind.LIMIT_REACHED -> Triple(
                ID_WARNING,
                NotificationChannels.WARNINGS,
                R.string.notif_limit_reached,
            )
            NotificationKind.GUARD_DEGRADED -> Triple(
                ID_DEGRADED,
                NotificationChannels.DEGRADED,
                R.string.notif_degraded,
            )
            NotificationKind.WINDOW_EXPIRING_1M -> Triple(
                ID_WINDOW,
                NotificationChannels.WINDOW,
                R.string.notif_window_expiring,
            )
        }
        val notification = buildNotification(channelId, context.getString(textRes), ongoing = kind == NotificationKind.STATUS_UPDATED)
        notificationManager.notify(id, notification)
    }

    fun buildStatusNotification(): Notification {
        NotificationChannels.ensureAll(context)
        return buildNotification(
            channelId = NotificationChannels.STATUS,
            text = context.getString(R.string.notif_status_body),
            ongoing = true,
        )
    }

    private fun buildNotification(channelId: String, text: String, ongoing: Boolean): Notification =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(context.getString(R.string.notif_status_title))
            .setContentText(text)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(ongoing)
            .build()

    companion object {
        const val ID_STATUS = 1001
        const val ID_WARNING = 1002
        const val ID_DEGRADED = 1003
        const val ID_WINDOW = 1004
    }
}
