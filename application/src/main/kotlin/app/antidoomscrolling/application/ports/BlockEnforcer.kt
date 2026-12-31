package app.antidoomscrolling.application.ports

import app.antidoomscrolling.common.block.BlockReason

interface BlockEnforcer {
    fun showBlock(reasons: Set<BlockReason>)

    fun hideBlock()

    fun goHome()
}
