package app.antidoomscrolling.crypto

import java.security.MessageDigest

object Fingerprint {
    private const val FINGERPRINT_BYTES = 12

    fun fromPublicKey(publicKeyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        val hex = digest.copyOfRange(0, FINGERPRINT_BYTES)
            .joinToString("") { "%02X".format(it) }
        return hex.chunked(4).joinToString("-")
    }
}
