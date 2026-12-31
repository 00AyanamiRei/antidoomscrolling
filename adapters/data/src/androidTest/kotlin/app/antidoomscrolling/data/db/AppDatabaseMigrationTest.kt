package app.antidoomscrolling.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrate1To2() {
        helper.createDatabase(dbName, 1).close()

        helper.runMigrationsAndValidate(dbName, 2, true, AppDatabase.MIGRATION_1_2).use { db ->
            val tables = queryTableNames(db)
            assertTrue("unlock_request table missing", "unlock_request" in tables)
            assertTrue("access_window table missing", "access_window" in tables)
        }
    }

    @Test
    fun migrate2To3() {
        helper.createDatabase(dbName, 2).close()

        helper.runMigrationsAndValidate(dbName, 3, true, AppDatabase.MIGRATION_2_3).use { db ->
            val tables = queryTableNames(db)
            assertTrue("partner_binding table missing", "partner_binding" in tables)
            assertTrue("used_nonce table missing", "used_nonce" in tables)
        }
    }

    @Test
    fun migrate3To4() {
        helper.createDatabase(dbName, 3).close()

        helper.runMigrationsAndValidate(dbName, 4, true, AppDatabase.MIGRATION_3_4).use { db ->
            val tables = queryTableNames(db)
            assertTrue("partner_challenge table missing", "partner_challenge" in tables)
        }
    }

    @Test
    fun migrateAll_1To4_preservesDataAndCreatesAllTables() {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO pool_app (package_name) VALUES ('com.example.social')")
            close()
        }

        helper.runMigrationsAndValidate(
            dbName,
            4,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
        ).use { db ->
            db.query("SELECT package_name FROM pool_app").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("com.example.social", cursor.getString(0))
            }

            db.execSQL(
                "INSERT INTO partner_challenge (id, request_id, nonce, expires_at_trusted_ms) " +
                    "VALUES (1, 'req-1', X'01020304', 999999)",
            )
            db.query("SELECT request_id, expires_at_trusted_ms FROM partner_challenge WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("req-1", cursor.getString(0))
                assertEquals(999999L, cursor.getLong(1))
            }
        }
    }

    private fun queryTableNames(db: androidx.sqlite.db.SupportSQLiteDatabase): Set<String> {
        val names = mutableSetOf<String>()
        db.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
            while (cursor.moveToNext()) {
                names.add(cursor.getString(0))
            }
        }
        return names
    }
}
