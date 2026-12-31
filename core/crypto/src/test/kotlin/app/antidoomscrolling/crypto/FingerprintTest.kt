package app.antidoomscrolling.crypto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FingerprintTest {
    @Test
    fun `fingerprint formats first 12 bytes of SHA-256 as six 4-char hex groups`() {
        val fp = Fingerprint.fromPublicKey(byteArrayOf(1, 2, 3, 4))
        assertEquals(6, fp.split('-').size)
        assertTrue(fp.split('-').all { it.length == 4 && it.all { c -> c in '0'..'9' || c in 'A'..'F' } })
        assertEquals(fp, Fingerprint.fromPublicKey(byteArrayOf(1, 2, 3, 4)))
    }
}
