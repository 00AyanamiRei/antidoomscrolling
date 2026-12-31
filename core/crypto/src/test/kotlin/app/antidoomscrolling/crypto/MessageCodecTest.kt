package app.antidoomscrolling.crypto

import app.antidoomscrolling.common.result.DomainResult
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MessageCodecTest {
    @Test
    fun `round trips DSBIND DSREQ and DSACK in PREFIX_VERSION_BASE64URL format`() {
        val nonce = ByteArray(16) { (it + 1).toByte() }
        val sig = ByteArray(64) { (it + 2).toByte() }

        val bindEncoded = MessageCodec.encode(DsBind(byteArrayOf(9, 8, 7), nonce))
        assertTrue(bindEncoded.startsWith("DSBIND:1:"))
        val bindDecoded = (MessageCodec.decode(bindEncoded) as DomainResult.Success).value as DsBind
        assertArrayEquals(byteArrayOf(9, 8, 7), bindDecoded.publicKeyBytes)
        assertArrayEquals(nonce, bindDecoded.nonce)

        val reqEncoded = MessageCodec.encode(DsReq("req-1", nonce, 123_456L))
        assertTrue(reqEncoded.startsWith("DSREQ:1:"))
        val reqDecoded = (MessageCodec.decode(reqEncoded) as DomainResult.Success).value as DsReq
        assertEquals("req-1", reqDecoded.requestId)
        assertEquals(123_456L, reqDecoded.expiresAtTrustedMs)
        assertArrayEquals(nonce, reqDecoded.nonce)

        val ackEncoded = MessageCodec.encode(DsAck("req-1", nonce, 123_456L, sig))
        assertTrue(ackEncoded.startsWith("DSACK:1:"))
        val ackDecoded = (MessageCodec.decode(ackEncoded) as DomainResult.Success).value as DsAck
        assertEquals("req-1", ackDecoded.requestId)
        assertArrayEquals(sig, ackDecoded.signatureRaw64)
    }

    @Test
    fun `rejects malformed format and unsupported version`() {
        assertEquals(DomainResult.Failure(Rejection.INVALID_FORMAT), MessageCodec.decode("garbage"))
        assertEquals(
            DomainResult.Failure(Rejection.UNSUPPORTED_VERSION),
            MessageCodec.decode("DSACK:99:AAAA"),
        )
    }
}
