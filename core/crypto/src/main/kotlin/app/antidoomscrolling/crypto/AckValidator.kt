package app.antidoomscrolling.crypto

import app.antidoomscrolling.common.result.DomainResult

data class PendingChallenge(
    val requestId: String,
    val nonce: ByteArray,
    val expiresAtTrustedMs: Long,
)

class AckValidator(
    private val verifier: CryptoVerifier,
) {
    fun validate(
        encodedAck: String,
        activeChallenge: PendingChallenge?,
        partnerPublicKeyBytes: ByteArray,
        usedNoncesHex: Set<String>,
        nowTrustedMs: Long,
    ): DomainResult<DsAck, Rejection> {
        val decoded = when (val result = MessageCodec.decode(encodedAck)) {
            is DomainResult.Failure -> return result
            is DomainResult.Success -> result.value
        }
        val ack = decoded as? DsAck
            ?: return DomainResult.Failure(Rejection.WRONG_MESSAGE_TYPE)
        val challenge = activeChallenge
            ?: return DomainResult.Failure(Rejection.NO_ACTIVE_REQUEST)
        if (ack.requestId != challenge.requestId) {
            return DomainResult.Failure(Rejection.REQUEST_ID_MISMATCH)
        }
        if (nowTrustedMs > challenge.expiresAtTrustedMs || ack.expiresAtTrustedMs != challenge.expiresAtTrustedMs) {
            return DomainResult.Failure(Rejection.EXPIRED)
        }
        if (!ack.nonce.contentEquals(challenge.nonce)) {
            return DomainResult.Failure(Rejection.NONCE_MISMATCH)
        }
        val nonceHex = ack.nonce.joinToString("") { "%02X".format(it) }
        if (nonceHex in usedNoncesHex) {
            return DomainResult.Failure(Rejection.NONCE_REPLAYED)
        }
        val derSignature = when (val converted = SignatureFormat.raw64ToDer(ack.signatureRaw64)) {
            is DomainResult.Failure -> return converted
            is DomainResult.Success -> converted.value
        }
        val signedBytes = SignedContent.build(
            prefix = DsAck.PREFIX,
            version = ack.version,
            requestId = ack.requestId,
            nonce = ack.nonce,
            expiresAtTrustedMs = ack.expiresAtTrustedMs,
        )
        if (!verifier.verify(partnerPublicKeyBytes, signedBytes, derSignature)) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        return DomainResult.Success(ack)
    }
}
