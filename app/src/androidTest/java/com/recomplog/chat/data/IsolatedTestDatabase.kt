package com.recomplog.chat.data

import android.content.Context
import androidx.room.Room
import java.io.File

/**
 * Room helpers for androidTest: always use a throwaway file, never
 * [AppDatabase.LIVE_DB_NAME] (the owner's live draft sessions).
 */
object IsolatedTestDatabase {
    fun file(
        context: Context,
        fileName: String,
    ): File {
        require(fileName != AppDatabase.LIVE_DB_NAME) {
            "androidTest must not open the live DB (${AppDatabase.LIVE_DB_NAME})"
        }
        require(!fileName.contains(AppDatabase.LIVE_DB_NAME)) {
            "androidTest DB name must not collide with live DB"
        }
        return File(context.filesDir, fileName)
    }

    /** Delete any prior file, then open a clean DB (use in `@Before`). */
    fun openFresh(
        context: Context,
        fileName: String,
    ): Pair<AppDatabase, File> {
        val dbFile = file(context, fileName)
        deleteSidecars(dbFile)
        return openExisting(context, dbFile) to dbFile
    }

    /** Reopen the same file without wiping (process-death stand-in). */
    fun reopen(
        context: Context,
        dbFile: File,
    ): AppDatabase {
        require(dbFile.name != AppDatabase.LIVE_DB_NAME) {
            "androidTest must not open the live DB (${AppDatabase.LIVE_DB_NAME})"
        }
        return openExisting(context, dbFile)
    }

    fun deleteSidecars(dbFile: File) {
        if (dbFile.exists()) {
            dbFile.delete()
        }
        File(dbFile.path + "-shm").delete()
        File(dbFile.path + "-wal").delete()
    }

    private fun openExisting(
        context: Context,
        dbFile: File,
    ): AppDatabase =
        Room
            .databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .fallbackToDestructiveMigration()
            .build()
}
