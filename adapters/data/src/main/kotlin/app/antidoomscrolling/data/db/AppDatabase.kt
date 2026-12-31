package app.antidoomscrolling.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.antidoomscrolling.data.db.dao.AccessWindowDao
import app.antidoomscrolling.data.db.dao.EventLogDao
import app.antidoomscrolling.data.db.dao.PartnerBindingDao
import app.antidoomscrolling.data.db.dao.PartnerChallengeDao
import app.antidoomscrolling.data.db.dao.PoolAppDao
import app.antidoomscrolling.data.db.dao.SettingsDao
import app.antidoomscrolling.data.db.dao.TrustedClockDao
import app.antidoomscrolling.data.db.dao.UnlockRequestDao
import app.antidoomscrolling.data.db.dao.UsageCursorDao
import app.antidoomscrolling.data.db.dao.UsageSessionDao
import app.antidoomscrolling.data.db.dao.UsedNonceDao
import app.antidoomscrolling.data.db.entities.AccessWindowEntity
import app.antidoomscrolling.data.db.entities.EventLogEntity
import app.antidoomscrolling.data.db.entities.PartnerBindingEntity
import app.antidoomscrolling.data.db.entities.PartnerChallengeEntity
import app.antidoomscrolling.data.db.entities.PoolAppEntity
import app.antidoomscrolling.data.db.entities.SettingsEntity
import app.antidoomscrolling.data.db.entities.TrustedClockEntity
import app.antidoomscrolling.data.db.entities.UnlockRequestEntity
import app.antidoomscrolling.data.db.entities.UsageCursorEntity
import app.antidoomscrolling.data.db.entities.UsageSessionEntity
import app.antidoomscrolling.data.db.entities.UsedNonceEntity

@Database(
    entities = [
        TrustedClockEntity::class,
        UsageCursorEntity::class,
        UsageSessionEntity::class,
        SettingsEntity::class,
        PoolAppEntity::class,
        EventLogEntity::class,
        UnlockRequestEntity::class,
        AccessWindowEntity::class,
        PartnerBindingEntity::class,
        UsedNonceEntity::class,
        PartnerChallengeEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trustedClockDao(): TrustedClockDao
    abstract fun usageCursorDao(): UsageCursorDao
    abstract fun usageSessionDao(): UsageSessionDao
    abstract fun settingsDao(): SettingsDao
    abstract fun poolAppDao(): PoolAppDao
    abstract fun eventLogDao(): EventLogDao
    abstract fun unlockRequestDao(): UnlockRequestDao
    abstract fun accessWindowDao(): AccessWindowDao
    abstract fun partnerBindingDao(): PartnerBindingDao
    abstract fun usedNonceDao(): UsedNonceDao
    abstract fun partnerChallengeDao(): PartnerChallengeDao

    companion object {
        const val DATABASE_NAME: String = "protection.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `unlock_request` (
                        `id` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `request_id` TEXT,
                        `remaining_ms` INTEGER NOT NULL,
                        `ready_window_duration_ms` INTEGER NOT NULL,
                        `last_uptime_ms` INTEGER NOT NULL,
                        `boot_count` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `access_window` (
                        `id` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `remaining_ms` INTEGER NOT NULL,
                        `source` TEXT,
                        `last_uptime_ms` INTEGER NOT NULL,
                        `boot_count` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `partner_binding` (
                        `id` INTEGER NOT NULL,
                        `public_key_bytes` BLOB NOT NULL,
                        `bound_at_trusted_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `used_nonce` (
                        `nonce_hex` TEXT NOT NULL,
                        `used_at_trusted_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`nonce_hex`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `partner_challenge` (
                        `id` INTEGER NOT NULL,
                        `request_id` TEXT NOT NULL,
                        `nonce` BLOB NOT NULL,
                        `expires_at_trusted_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(DatabaseCallback())
                .build()
    }
}
