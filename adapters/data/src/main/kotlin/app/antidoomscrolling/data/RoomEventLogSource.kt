package app.antidoomscrolling.data

import app.antidoomscrolling.data.db.AppDatabase
import app.antidoomscrolling.data.db.entities.EventLogEntity
import kotlinx.coroutines.flow.Flow

class RoomEventLogSource(
    private val database: AppDatabase,
) {
    fun observeRecent(limit: Int): Flow<List<EventLogEntity>> =
        database.eventLogDao().observeRecent(limit)

    suspend fun append(
        tsTrustedMs: Long,
        eventType: String,
        payloadJson: String,
        schemaVersion: Int = 1,
    ) {
        database.eventLogDao().insertAll(
            listOf(
                EventLogEntity(
                    tsTrustedMs = tsTrustedMs,
                    eventType = eventType,
                    schemaVersion = schemaVersion,
                    payloadJson = payloadJson,
                ),
            ),
        )
    }
}
