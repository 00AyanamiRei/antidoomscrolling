package app.antidoomscrolling.application.ports

import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.time.TrustedClockState
import app.antidoomscrolling.unlock.AccessWindow
import app.antidoomscrolling.unlock.UnlockRequest

data class PersistedState(
    val clockState: TrustedClockState,
    val poolState: PoolState,
    val onboardingCompleted: Boolean = false,
    val unlockRequest: UnlockRequest = UnlockRequest.Idle,
    val accessWindow: AccessWindow = AccessWindow.Closed,
    val safeReplayFromWall: WallMs = poolState.cursor.safeReplayFromWall,
)
