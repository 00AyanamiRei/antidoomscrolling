package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.crypto.AckValidator
import app.antidoomscrolling.crypto.CryptoVerifier
import app.antidoomscrolling.crypto.DsAck
import app.antidoomscrolling.crypto.MessageCodec
import app.antidoomscrolling.crypto.PendingChallenge
import app.antidoomscrolling.crypto.Rejection
import app.antidoomscrolling.crypto.SignatureFormat
import app.antidoomscrolling.crypto.SignedContent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec

class PartnerAuthorizerTest {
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

    private val authorizer = PartnerAuthorizer(AckValidator(verifier))

    @Test
    fun `valid DSACK opens partner access window`() {
        val nonce = ByteArray(16) { it.toByte() }
        val content = SignedContent.build(DsAck.PREFIX, DsAck.CURRENT_VERSION, "req-1", nonce, 10_000L)
        val der = Signature.getInstance("SHA256withECDSA").run {
            initSign(keyPair.private)
            update(content)
            sign()
        }
        val raw = (SignatureFormat.derToRaw64(der) as DomainResult.Success).value
        val encoded = MessageCodec.encode(DsAck("req-1", nonce, 10_000L, raw))
        val challenge = PendingChallenge("req-1", nonce, 10_000L)

        val res = authorizer.authorize(
            encodedAck = encoded,
            activeChallenge = challenge,
            partnerPublicKeyBytes = keyPair.public.encoded,
            usedNoncesHex = emptySet(),
            nowTrustedMs = 5_000L,
            windowDurationMs = 120_000L,
            uptimeMs = UptimeMs(1_000L),
            bootCount = 1,
        )
        assertTrue(res is DomainResult.Success)
        val (_, window) = (res as DomainResult.Success).value
        assertEquals(WindowSource.PARTNER, window.source)
        assertEquals(120_000L, window.remainingMs)
    }

    @Test
    fun `invalid ack returns rejection`() {
        val res = authorizer.authorize(
            encodedAck = "bad",
            activeChallenge = null,
            partnerPublicKeyBytes = keyPair.public.encoded,
            usedNoncesHex = emptySet(),
            nowTrustedMs = 5_000L,
            windowDurationMs = 120_000L,
            uptimeMs = UptimeMs(1_000L),
            bootCount = 1,
        )
        assertEquals(DomainResult.Failure(Rejection.INVALID_FORMAT), res)
    }
}
