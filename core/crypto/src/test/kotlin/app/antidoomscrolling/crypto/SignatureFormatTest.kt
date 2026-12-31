package app.antidoomscrolling.crypto

import app.antidoomscrolling.common.result.DomainResult
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SignatureFormatTest {
    @Test
    fun `round trips raw64 with leading zero and high-bit sign byte`() {
        val r = ByteArray(32).also { it[0] = 0x80.toByte(); it[31] = 0x11 }
        val s = ByteArray(32).also { it[1] = 0x05; it[31] = 0x7F }
        val raw = r + s

        val der = (SignatureFormat.raw64ToDer(raw) as DomainResult.Success).value
        val back = (SignatureFormat.derToRaw64(der) as DomainResult.Success).value
        assertArrayEquals(raw, back)
    }

    @Test
    fun `rejects invalid raw length and malformed der`() {
        assertEquals(
            DomainResult.Failure(Rejection.INVALID_SIGNATURE),
            SignatureFormat.raw64ToDer(ByteArray(63)),
        )
        assertTrue(SignatureFormat.derToRaw64(byteArrayOf(0x01, 0x02)) is DomainResult.Failure)
    }
}
