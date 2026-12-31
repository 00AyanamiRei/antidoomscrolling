package app.antidoomscrolling.accessibility

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import app.antidoomscrolling.common.block.BlockReason

class BlockOverlay(
    private val context: Context,
    private val onGoHome: () -> Unit,
    private val onOpenApp: () -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    @Volatile
    private var currentView: View? = null

    fun show(reasons: Set<BlockReason>) {
        if (!Settings.canDrawOverlays(context)) return
        val formatted = formatReasons(reasons)
        runOnMain {
            val existing = currentView
            if (existing != null) {
                existing.findViewById<TextView>(R.id.overlay_block_reason)?.text = formatted
                return@runOnMain
            }
            val view = LayoutInflater.from(context).inflate(R.layout.overlay_block, null, false)
            view.findViewById<TextView>(R.id.overlay_block_reason)?.text = formatted
            view.findViewById<Button>(R.id.overlay_block_open_app_button)?.setOnClickListener {
                hideInternal()
                onOpenApp()
            }
            view.findViewById<Button>(R.id.overlay_block_home_button)?.setOnClickListener {
                hideInternal()
                onGoHome()
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.CENTER
            }
            try {
                windowManager.addView(view, params)
                currentView = view
            } catch (_: WindowManager.BadTokenException) {
                currentView = null
            } catch (_: SecurityException) {
                currentView = null
            } catch (_: IllegalStateException) {
                currentView = null
            }
        }
    }

    fun hide() {
        runOnMain { hideInternal() }
    }

    private fun hideInternal() {
        val view = currentView ?: return
        currentView = null
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
            // View was already detached by the system.
        }
    }

    private fun formatReasons(reasons: Set<BlockReason>): String {
        if (reasons.isEmpty()) return context.getString(R.string.overlay_block_reason_limit)
        return reasons.joinToString("\n") { reason ->
            when (reason) {
                BlockReason.LimitReached -> context.getString(R.string.overlay_block_reason_limit)
                is BlockReason.Degraded -> context.getString(
                    R.string.overlay_block_reason_degraded,
                    reason.reason.name,
                )
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
