package app.antidoomscrolling.crypto

import app.antidoomscrolling.common.result.DomainResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64

object MessageCodec {
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    fun encode(message: CryptoMessage): String {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { dos ->
            when (message) {
                is DsBind -> {
                    dos.writeBytesWithLength(message.publicKeyBytes)
                    dos.writeBytesWithLength(message.nonce)
                }
                is DsReq -> {
                    dos.writeBytesWithLength(message.requestId.toByteArray(StandardCharsets.UTF_8))
                    dos.writeBytesWithLength(message.nonce)
                    dos.writeLong(message.expiresAtTrustedMs)
                }
                is DsAck -> {
                    dos.writeBytesWithLength(message.requestId.toByteArray(StandardCharsets.UTF_8))
                    dos.writeBytesWithLength(message.nonce)
                    dos.writeLong(message.expiresAtTrustedMs)
                    dos.writeBytesWithLength(message.signatureRaw64)
                }
            }
        }
        val b64 = encoder.encodeToString(out.toByteArray())
        return "${message.prefix}:${message.version}:$b64"
    }

    fun decode(encoded: String): DomainResult<CryptoMessage, Rejection> {
        val parts = encoded.split(':')
        if (parts.size != 3) {
            return DomainResult.Failure(Rejection.INVALID_FORMAT)
        }
        val prefix = parts[0]
        val version = parts[1].toIntOrNull()
            ?: return DomainResult.Failure(Rejection.INVALID_FORMAT)
        if (version != 1) {
            return DomainResult.Failure(Rejection.UNSUPPORTED_VERSION)
        }
        val payload = try {
            decoder.decode(parts[2])
        } catch (_: IllegalArgumentException) {
            return DomainResult.Failure(Rejection.INVALID_FORMAT)
        }
        return try {
            DataInputStream(ByteArrayInputStream(payload)).use { dis ->
                when (prefix) {
                    DsBind.PREFIX -> DomainResult.Success(
                        DsBind(
                            publicKeyBytes = dis.readBytesWithLength(),
                            nonce = dis.readBytesWithLength(),
                            version = version,
                        ),
                    )
                    DsReq.PREFIX -> DomainResult.Success(
                        DsReq(
                            requestId = String(dis.readBytesWithLength(), StandardCharsets.UTF_8),
                            nonce = dis.readBytesWithLength(),
                            expiresAtTrustedMs = dis.readLong(),
                            version = version,
                        ),
                    )
                    DsAck.PREFIX -> DomainResult.Success(
                        DsAck(
                            requestId = String(dis.readBytesWithLength(), StandardCharsets.UTF_8),
                            nonce = dis.readBytesWithLength(),
                            expiresAtTrustedMs = dis.readLong(),
                            signatureRaw64 = dis.readBytesWithLength(),
                            version = version,
                        ),
                    )
                    else -> DomainResult.Failure(Rejection.WRONG_MESSAGE_TYPE)
                }
            }
        } catch (_: Throwable) {
            DomainResult.Failure(Rejection.INVALID_FORMAT)
        }
    }

    private fun DataOutputStream.writeBytesWithLength(bytes: ByteArray) {
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readBytesWithLength(): ByteArray {
        val len = readInt()
        require(len in 0..MAX_FIELD_BYTES) { "Invalid field length" }
        return ByteArray(len).also { readFully(it) }
    }

    private const val MAX_FIELD_BYTES = 4096
}
