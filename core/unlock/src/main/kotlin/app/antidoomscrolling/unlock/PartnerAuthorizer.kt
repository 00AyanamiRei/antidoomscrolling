package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.crypto.AckValidator
import app.antidoomscrolling.crypto.DsAck
import app.antidoomscrolling.crypto.PendingChallenge
import app.antidoomscrolling.crypto.Rejection

class PartnerAuthorizer(
    private val ackValidator: AckValidator,
) {
    fun authorize(
        encodedAck: String,
        activeChallenge: PendingChallenge?,
        partnerPublicKeyBytes: ByteArray,
        usedNoncesHex: Set<String>,
        nowTrustedMs: Long,
        windowDurationMs: Long,
        uptimeMs: UptimeMs,
        bootCount: Int,
    ): DomainResult<Pair<DsAck, AccessWindow.Open>, Rejection> {
        val ack = when (
            val validation = ackValidator.validate(
                encodedAck = encodedAck,
                activeChallenge = activeChallenge,
                partnerPublicKeyBytes = partnerPublicKeyBytes,
                usedNoncesHex = usedNoncesHex,
                nowTrustedMs = nowTrustedMs,
            )
        ) {
            is DomainResult.Failure -> return validation
            is DomainResult.Success -> validation.value
        }
        val window = AccessWindow.Open(
            remainingMs = windowDurationMs,
            source = WindowSource.PARTNER,
            lastUptimeMs = uptimeMs,
            bootCount = bootCount,
        )
        return DomainResult.Success(ack to window)
    }
}
