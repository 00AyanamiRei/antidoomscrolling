package app.antidoomscrolling.accessibility

import android.accessibilityservice.AccessibilityService
import app.antidoomscrolling.application.ports.BlockEnforcer
import app.antidoomscrolling.common.block.BlockReason

class BlockEnforcerImpl(
    private val serviceProvider: () -> AccessibilityService?,
    private val overlay: BlockOverlay? = null,
    private val isForegroundPackageBlocked: () -> Boolean = { false },
) : BlockEnforcer {
    @Volatile
    var lastReasons: Set<BlockReason> = emptySet()
        private set

    override fun showBlock(reasons: Set<BlockReason>) {
        lastReasons = reasons
        if (isForegroundPackageBlocked()) {
            goHome()
            overlay?.show(reasons)
        }
    }

    fun showOverlay(reasons: Set<BlockReason>) {
        lastReasons = reasons
        overlay?.show(reasons)
    }

    override fun hideBlock() {
        lastReasons = emptySet()
        overlay?.hide()
    }

    override fun goHome() {
        serviceProvider()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }
}
