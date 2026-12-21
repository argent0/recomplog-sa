package com.recomplog.chat.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SessionEntity::class,
        DraftProductEntity::class,
        DraftConsumptionEntity::class,
        DraftScaleEntity::class,
        DraftSleepEntity::class,
        OutboxEntity::class,
        ProductCacheEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    abstract fun draftDao(): DraftDao

    abstract fun productCacheDao(): ProductCacheDao

    companion object {
        /** On-device Room file for the real app. Instrumented tests must not open this. */
        const val LIVE_DB_NAME = "recomplog_chat.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        LIVE_DB_NAME,
                    )
                    // Local drafts only; wipe rather than migrate across early items.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }

        /** Test helper: clear the process-wide singleton. */
        internal fun clearInstance() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
