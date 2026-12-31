package app.antidoomscrolling.platform.crypto

import app.antidoomscrolling.crypto.CryptoVerifier
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

class KeystoreVerifier : CryptoVerifier {
    override fun verify(publicKeyBytes: ByteArray, data: ByteArray, signatureDer: ByteArray): Boolean = try {
        val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(publicKeyBytes))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(publicKey)
            update(data)
            verify(signatureDer)
        }
    } catch (_: Throwable) {
        false
    }
}
