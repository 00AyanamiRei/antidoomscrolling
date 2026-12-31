package app.antidoomscrolling.application.engine

import app.antidoomscrolling.common.block.BlockReason

sealed interface BlockVerdict {
    data object Allowed : BlockVerdict

    data class Blocked(val reasons: Set<BlockReason>) : BlockVerdict
}

data class BlockPolicy(
    val verdict: BlockVerdict = BlockVerdict.Allowed,
    val blockedPackages: Set<String> = emptySet(),
    val settingsGuardActive: Boolean = false,
    val mode: EnforcementMode = EnforcementMode.FULL,
) {
    fun evaluate(packageName: String): BlockVerdict = when (val current = verdict) {
        is BlockVerdict.Allowed -> BlockVerdict.Allowed
        is BlockVerdict.Blocked -> if (packageName in blockedPackages) current else BlockVerdict.Allowed
    }
}
