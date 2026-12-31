package app.antidoomscrolling.crypto

import app.antidoomscrolling.common.result.DomainResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec

class AckValidatorTest {
    private val keyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    private val verifier = object : CryptoVerifier {
        override fun verify(publicKeyBytes: ByteArray, data: ByteArray, signatureDer: ByteArray): Boolean = try {
            val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(publicKeyBytes))
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(pub)
                update(data)
                verify(signatureDer)
            }
        } catch (_: Throwable) {
            false
        }
    }

    private val validator = AckValidator(verifier)

    private fun signWithPrefix(prefix: String, reqId: String, nonce: ByteArray, expiresAt: Long): ByteArray {
        val content = SignedContent.build(prefix, DsAck.CURRENT_VERSION, reqId, nonce, expiresAt)
        val sigDer = Signature.getInstance("SHA256withECDSA").run {
            initSign(keyPair.private)
            update(content)
            sign()
        }
        return (SignatureFormat.derToRaw64(sigDer) as DomainResult.Success).value
    }

    @Test
    fun `accepts valid signed DSACK`() {
        val nonce = ByteArray(16) { it.toByte() }
        val challenge = PendingChallenge("req-1", nonce, expiresAtTrustedMs = 10_000L)
        val sigRaw = signWithPrefix(DsAck.PREFIX, "req-1", nonce, 10_000L)
        val encoded = MessageCodec.encode(DsAck("req-1", nonce, 10_000L, sigRaw))

        val result = validator.validate(
            encodedAck = encoded,
            activeChallenge = challenge,
            partnerPublicKeyBytes = keyPair.public.encoded,
            usedNoncesHex = emptySet(),
            nowTrustedMs = 5_000L,
        )
        assertTrue(result is DomainResult.Success)
    }

    @Test
    fun `rejects domain-swapped DSBIND signature replayed nonce expired and corrupted signature`() {
        val nonce = ByteArray(16) { (it + 5).toByte() }
        val nonceHex = nonce.joinToString("") { "%02X".format(it) }
        val challenge = PendingChallenge("req-1", nonce, expiresAtTrustedMs = 10_000L)

        // Domain separation: signed as DSBIND instead of DSACK
        val swappedSig = signWithPrefix(DsBind.PREFIX, "req-1", nonce, 10_000L)
        val swappedAck = MessageCodec.encode(DsAck("req-1", nonce, 10_000L, swappedSig))
        assertEquals(
            DomainResult.Failure(Rejection.INVALID_SIGNATURE),
            validator.validate(swappedAck, challenge, keyPair.public.encoded, emptySet(), 5_000L),
        )

        // Valid signature reused with replay nonce
        val validSig = signWithPrefix(DsAck.PREFIX, "req-1", nonce, 10_000L)
        val validAck = MessageCodec.encode(DsAck("req-1", nonce, 10_000L, validSig))
        assertEquals(
            DomainResult.Failure(Rejection.NONCE_REPLAYED),
            validator.validate(validAck, challenge, keyPair.public.encoded, setOf(nonceHex), 5_000L),
        )

        // Expired
        assertEquals(
            DomainResult.Failure(Rejection.EXPIRED),
            validator.validate(validAck, challenge, keyPair.public.encoded, emptySet(), 10_001L),
        )

        // Corrupted signature
        val badSig = validSig.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        val badAck = MessageCodec.encode(DsAck("req-1", nonce, 10_000L, badSig))
        assertEquals(
            DomainResult.Failure(Rejection.INVALID_SIGNATURE),
            validator.validate(badAck, challenge, keyPair.public.encoded, emptySet(), 5_000L),
        )

        // Wrong message type (DSREQ passed instead of DSACK)
        val reqEncoded = MessageCodec.encode(DsReq("req-1", nonce, 10_000L))
        assertEquals(
            DomainResult.Failure(Rejection.WRONG_MESSAGE_TYPE),
            validator.validate(reqEncoded, challenge, keyPair.public.encoded, emptySet(), 5_000L),
        )
    }
}
