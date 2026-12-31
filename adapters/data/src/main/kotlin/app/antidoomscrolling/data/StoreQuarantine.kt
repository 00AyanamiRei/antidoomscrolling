package app.antidoomscrolling.data

import android.content.Context
import app.antidoomscrolling.data.db.AppDatabase
import java.io.File

class StoreQuarantine(
    private val context: Context,
) {
    fun quarantineCurrentDatabase(tag: String): File? {
        val dbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        if (!dbFile.exists()) return null
        val quarantineDir = File(context.noBackupFilesDir, "quarantine").apply { mkdirs() }
        val target = File(quarantineDir, "${AppDatabase.DATABASE_NAME}.$tag")
        val moved = dbFile.renameTo(target)
        return if (moved) target else null
    }
}
