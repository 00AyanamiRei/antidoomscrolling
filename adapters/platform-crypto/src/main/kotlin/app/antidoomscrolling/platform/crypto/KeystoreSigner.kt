package app.antidoomscrolling.platform.crypto

import app.antidoomscrolling.crypto.CryptoSigner
import java.security.Signature

class KeystoreSigner(
    private val keyManager: KeystoreKeyManager,
) : CryptoSigner {
    override fun sign(data: ByteArray): ByteArray {
        val privateKey = keyManager.privateKeyOrNull()
            ?: error("Signing key is not available in Android Keystore.")
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(privateKey)
            update(data)
            sign()
        }
    }
}
