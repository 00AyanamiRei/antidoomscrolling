package app.antidoomscrolling.crypto

sealed interface CryptoMessage {
    val prefix: String
    val version: Int
}

class DsBind(
    val publicKeyBytes: ByteArray,
    val nonce: ByteArray,
    override val version: Int = CURRENT_VERSION,
) : CryptoMessage {
    override val prefix: String = PREFIX

    companion object {
        const val PREFIX = "DSBIND"
        const val CURRENT_VERSION = 1
    }
}

class DsReq(
    val requestId: String,
    val nonce: ByteArray,
    val expiresAtTrustedMs: Long,
    override val version: Int = CURRENT_VERSION,
) : CryptoMessage {
    override val prefix: String = PREFIX

    companion object {
        const val PREFIX = "DSREQ"
        const val CURRENT_VERSION = 1
    }
}

class DsAck(
    val requestId: String,
    val nonce: ByteArray,
    val expiresAtTrustedMs: Long,
    val signatureRaw64: ByteArray,
    override val version: Int = CURRENT_VERSION,
) : CryptoMessage {
    override val prefix: String = PREFIX

    companion object {
        const val PREFIX = "DSACK"
        const val CURRENT_VERSION = 1
    }
}
