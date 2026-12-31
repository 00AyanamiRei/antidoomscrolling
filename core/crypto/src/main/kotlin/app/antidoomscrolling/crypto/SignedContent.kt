package app.antidoomscrolling.crypto

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets

object SignedContent {
    fun build(
        prefix: String,
        version: Int,
        requestId: String,
        nonce: ByteArray,
        expiresAtTrustedMs: Long,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { dos ->
            val prefixBytes = prefix.toByteArray(StandardCharsets.UTF_8)
            dos.writeInt(prefixBytes.size)
            dos.write(prefixBytes)
            dos.writeInt(version)
            val reqBytes = requestId.toByteArray(StandardCharsets.UTF_8)
            dos.writeInt(reqBytes.size)
            dos.write(reqBytes)
            dos.writeInt(nonce.size)
            dos.write(nonce)
            dos.writeLong(expiresAtTrustedMs)
        }
        return out.toByteArray()
    }
}
