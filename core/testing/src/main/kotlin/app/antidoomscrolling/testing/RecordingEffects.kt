package app.antidoomscrolling.testing

import app.antidoomscrolling.application.ports.BlockEnforcer
import app.antidoomscrolling.application.ports.Notifier
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.engine.NotificationKind

class RecordingEffects : Notifier, BlockEnforcer {
    val notifications = mutableListOf<NotificationKind>()
    val shownBlocks = mutableListOf<Set<BlockReason>>()
    var hideBlockCount: Int = 0
        private set
    var goHomeCount: Int = 0
        private set

    override fun notify(kind: NotificationKind) {
        notifications.add(kind)
    }

    override fun showBlock(reasons: Set<BlockReason>) {
        shownBlocks.add(reasons)
    }

    override fun hideBlock() {
        hideBlockCount++
    }

    override fun goHome() {
        goHomeCount++
    }
}
