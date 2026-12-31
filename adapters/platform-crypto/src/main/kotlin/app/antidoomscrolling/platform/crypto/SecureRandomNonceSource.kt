package app.antidoomscrolling.platform.crypto

import app.antidoomscrolling.crypto.NonceSource
import java.security.SecureRandom

class SecureRandomNonceSource : NonceSource {
    private val secureRandom = SecureRandom()

    override fun nextNonce(sizeBytes: Int): ByteArray =
        ByteArray(sizeBytes).also { secureRandom.nextBytes(it) }
}
