package app.antidoomscrolling.time

import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.WallMs
import kotlin.math.abs

enum class ReAnchorRejectReason {
    AUTO_TIME_DISABLED,
    AUTO_TIME_ZONE_DISABLED,
    COOLDOWN_ACTIVE,
    NETWORK_TIME_MISSING,
    NETWORK_TIME_MISMATCH,
}

sealed interface ReAnchorDecision {
    data class Accept(val newWallAnchor: WallMs) : ReAnchorDecision

    data class Reject(val reason: ReAnchorRejectReason) : ReAnchorDecision
}

object ReAnchorPolicy {
    const val UNTRUSTED_COOLDOWN_MS: Long = 2 * 60 * 1000L
    const val FORWARD_JUMP_THRESHOLD_MS: Long = 5 * 60 * 1000L
    const val NETWORK_TOLERANCE_MS: Long = 2 * 60 * 1000L

    fun evaluate(
        extrapolatedTrusted: TrustedInstant,
        lastTrusted: TrustedInstant,
        candidateWall: WallMs,
        networkTime: WallMs?,
        autoTimeEnabled: Boolean,
        autoTimeZoneEnabled: Boolean,
        untrustedExitTrusted: TrustedInstant?,
        isReboot: Boolean,
    ): ReAnchorDecision {
        if (!autoTimeEnabled) {
            return ReAnchorDecision.Reject(ReAnchorRejectReason.AUTO_TIME_DISABLED)
        }
        if (!autoTimeZoneEnabled) {
            return ReAnchorDecision.Reject(ReAnchorRejectReason.AUTO_TIME_ZONE_DISABLED)
        }
        if (untrustedExitTrusted != null && !isReboot) {
            val elapsedSinceExit = extrapolatedTrusted.epochMs - untrustedExitTrusted.epochMs
            if (elapsedSinceExit < UNTRUSTED_COOLDOWN_MS) {
                return ReAnchorDecision.Reject(ReAnchorRejectReason.COOLDOWN_ACTIVE)
            }
        }
        val forwardJump = candidateWall.epochMs - extrapolatedTrusted.epochMs
        if (forwardJump > FORWARD_JUMP_THRESHOLD_MS) {
            if (networkTime == null) {
                return ReAnchorDecision.Reject(ReAnchorRejectReason.NETWORK_TIME_MISSING)
            }
            if (abs(candidateWall.epochMs - networkTime.epochMs) > NETWORK_TOLERANCE_MS) {
                return ReAnchorDecision.Reject(ReAnchorRejectReason.NETWORK_TIME_MISMATCH)
            }
        }
        val anchoredMs = maxOf(lastTrusted.epochMs, candidateWall.epochMs)
        return ReAnchorDecision.Accept(WallMs(anchoredMs))
    }
}
