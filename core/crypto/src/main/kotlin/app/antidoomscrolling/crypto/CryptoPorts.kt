package app.antidoomscrolling.crypto

interface CryptoSigner {
    fun sign(data: ByteArray): ByteArray
}

interface CryptoVerifier {
    fun verify(publicKeyBytes: ByteArray, data: ByteArray, signatureDer: ByteArray): Boolean
}

interface NonceSource {
    fun nextNonce(sizeBytes: Int = 16): ByteArray
}
