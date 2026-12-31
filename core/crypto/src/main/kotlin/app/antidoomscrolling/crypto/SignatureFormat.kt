package app.antidoomscrolling.crypto

import app.antidoomscrolling.common.result.DomainResult

object SignatureFormat {
    const val RAW_P256_LENGTH = 64
    private const val COORD_LENGTH = 32

    fun derToRaw64(der: ByteArray): DomainResult<ByteArray, Rejection> {
        if (der.size < 8 || der[0] != 0x30.toByte()) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        val seqLen = der[1].toInt() and 0xFF
        if (seqLen + 2 != der.size) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        var offset = 2
        if (offset >= der.size || der[offset] != 0x02.toByte()) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        offset++
        val rLen = der[offset].toInt() and 0xFF
        offset++
        if (rLen <= 0 || offset + rLen > der.size) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        val rBytes = der.copyOfRange(offset, offset + rLen)
        offset += rLen

        if (offset >= der.size || der[offset] != 0x02.toByte()) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        offset++
        val sLen = der[offset].toInt() and 0xFF
        offset++
        if (sLen <= 0 || offset + sLen != der.size) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        val sBytes = der.copyOfRange(offset, offset + sLen)

        val rFixed = toFixed32(rBytes) ?: return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        val sFixed = toFixed32(sBytes) ?: return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        return DomainResult.Success(rFixed + sFixed)
    }

    fun raw64ToDer(raw: ByteArray): DomainResult<ByteArray, Rejection> {
        if (raw.size != RAW_P256_LENGTH) {
            return DomainResult.Failure(Rejection.INVALID_SIGNATURE)
        }
        val rDer = encodeDerInt(raw.copyOfRange(0, COORD_LENGTH))
        val sDer = encodeDerInt(raw.copyOfRange(COORD_LENGTH, RAW_P256_LENGTH))
        val totalLen = 2 + rDer.size + 2 + sDer.size
        val out = ByteArray(2 + totalLen)
        var pos = 0
        out[pos++] = 0x30
        out[pos++] = totalLen.toByte()
        out[pos++] = 0x02
        out[pos++] = rDer.size.toByte()
        rDer.copyInto(out, pos)
        pos += rDer.size
        out[pos++] = 0x02
        out[pos++] = sDer.size.toByte()
        sDer.copyInto(out, pos)
        return DomainResult.Success(out)
    }

    private fun toFixed32(input: ByteArray): ByteArray? {
        var start = 0
        while (start < input.size - 1 && input[start] == 0.toByte()) {
            start++
        }
        val strippedLen = input.size - start
        if (strippedLen > COORD_LENGTH) return null
        val out = ByteArray(COORD_LENGTH)
        input.copyInto(out, destinationOffset = COORD_LENGTH - strippedLen, startIndex = start)
        return out
    }

    private fun encodeDerInt(unsigned32: ByteArray): ByteArray {
        var start = 0
        while (start < unsigned32.size - 1 && unsigned32[start] == 0.toByte()) {
            start++
        }
        val stripped = unsigned32.copyOfRange(start, unsigned32.size)
        return if ((stripped[0].toInt() and 0x80) != 0) {
            byteArrayOf(0x00) + stripped
        } else {
            stripped
        }
    }
}
