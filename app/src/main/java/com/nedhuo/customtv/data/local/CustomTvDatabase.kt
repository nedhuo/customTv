package com.nedhuo.customtv.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nedhuo.customtv.data.local.dao.*
import com.nedhuo.customtv.data.local.entity.*

/**
 * Room database for CustomTV application
 */
@Database(
    entities = [
        VideoEntity::class,
        CategoryEntity::class,
        DownloadEntity::class,
        PlaybackHistoryEntity::class,
        VideoSourceEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class CustomTvDatabase : RoomDatabase() {

    abstract fun videoDao(): VideoDao
    abstract fun categoryDao(): CategoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun videoSourceDao(): VideoSourceDao

    companion object {
        const val DATABASE_NAME = "customtv_database"

        /**
         * Migration from version 1 to 2
         * Add parsing status and progress fields to video_sources table
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN parsingStatus TEXT NOT NULL DEFAULT 'IDLE'
                """)
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN lastParsedAt INTEGER
                """)
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN lastErrorMessage TEXT
                """)
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN videoCount INTEGER NOT NULL DEFAULT 0
                """)
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN parseProgressStep TEXT
                """)
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN parseProgressValue REAL NOT NULL DEFAULT 0.0
                """)
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN parseProgressCurrent INTEGER NOT NULL DEFAULT 0
                """)
                database.execSQL("""
                    ALTER TABLE video_sources
                    ADD COLUMN parseProgressTotal INTEGER NOT NULL DEFAULT 0
                """)
            }
        }
    }
}
