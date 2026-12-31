package app.antidoomscrolling.watchdog

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat

class WatchdogService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var notifier: NotifierImpl
    private var running = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            hooks?.onTick?.invoke()
            val delayMs = hooks?.pollIntervalMs?.invoke() ?: DEFAULT_TICK_MS
            handler.postDelayed(this, delayMs.coerceAtLeast(MIN_TICK_MS))
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifier = NotifierImpl(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NotifierImpl.ID_STATUS,
            notifier.buildStatusNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        if (!running) {
            running = true
            handler.post(tickRunnable)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tickRunnable)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    data class Hooks(
        val onTick: () -> Unit,
        val pollIntervalMs: () -> Long,
    )

    companion object {
        private const val DEFAULT_TICK_MS = 60_000L
        private const val MIN_TICK_MS = 5_000L

        @Volatile
        var hooks: Hooks? = null

        fun start(context: Context) {
            val intent = Intent(context, WatchdogService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
