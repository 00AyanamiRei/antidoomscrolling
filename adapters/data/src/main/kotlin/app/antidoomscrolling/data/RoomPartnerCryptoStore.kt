package app.antidoomscrolling.data

import app.antidoomscrolling.data.db.AppDatabase
import app.antidoomscrolling.data.db.entities.PartnerBindingEntity
import app.antidoomscrolling.data.db.entities.PartnerChallengeEntity
import app.antidoomscrolling.data.db.entities.UsedNonceEntity

data class StoredPartnerChallenge(
    val requestId: String,
    val nonce: ByteArray,
    val expiresAtTrustedMs: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StoredPartnerChallenge) return false
        return requestId == other.requestId &&
            nonce.contentEquals(other.nonce) &&
            expiresAtTrustedMs == other.expiresAtTrustedMs
    }

    override fun hashCode(): Int {
        var result = requestId.hashCode()
        result = 31 * result + nonce.contentHashCode()
        result = 31 * result + expiresAtTrustedMs.hashCode()
        return result
    }
}

class RoomPartnerCryptoStore(
    private val database: AppDatabase,
) {
    suspend fun loadPartnerPublicKey(): ByteArray? =
        database.partnerBindingDao().get()?.publicKeyBytes

    suspend fun savePartnerPublicKey(
        publicKeyBytes: ByteArray,
        boundAtTrustedMs: Long,
    ) {
        database.partnerBindingDao().upsert(
            PartnerBindingEntity(
                publicKeyBytes = publicKeyBytes,
                boundAtTrustedMs = boundAtTrustedMs,
            ),
        )
    }

    suspend fun loadUsedNoncesHex(): Set<String> =
        database.usedNonceDao().getAllHex().toSet()

    suspend fun recordUsedNonceHex(
        nonceHex: String,
        usedAtTrustedMs: Long,
    ) {
        database.usedNonceDao().insert(
            UsedNonceEntity(
                nonceHex = nonceHex,
                usedAtTrustedMs = usedAtTrustedMs,
            ),
        )
    }

    suspend fun loadActiveChallenge(): StoredPartnerChallenge? =
        database.partnerChallengeDao().get()?.let { entity ->
            StoredPartnerChallenge(
                requestId = entity.requestId,
                nonce = entity.nonce,
                expiresAtTrustedMs = entity.expiresAtTrustedMs,
            )
        }

    suspend fun saveActiveChallenge(
        requestId: String,
        nonce: ByteArray,
        expiresAtTrustedMs: Long,
    ) {
        database.partnerChallengeDao().upsert(
            PartnerChallengeEntity(
                requestId = requestId,
                nonce = nonce,
                expiresAtTrustedMs = expiresAtTrustedMs,
            ),
        )
    }

    suspend fun clearActiveChallenge() {
        database.partnerChallengeDao().clear()
    }
}
