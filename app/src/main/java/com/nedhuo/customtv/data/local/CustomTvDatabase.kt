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
        TvBoxSourceEntity::class,
        SiteEntity::class,
        DownloadEntity::class,
        PlaybackHistoryEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class CustomTvDatabase : RoomDatabase() {

    abstract fun videoDao(): VideoDao
    abstract fun tvBoxSourceDao(): TvBoxSourceDao
    abstract fun siteDao(): SiteDao
    abstract fun downloadDao(): DownloadDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao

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
        
        /**
         * Migration from version 2 to 3
         * Add AppConfig entity and extend VideoSource entity with TVBox fields
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create app_config table
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `app_config` (
                        `id` INTEGER NOT NULL, 
                        `spider` TEXT, 
                        `wallpaper` TEXT, 
                        `currentSourceId` TEXT, 
                        `jsonConfigUrl` TEXT, 
                        `updatedAt` INTEGER NOT NULL, 
                        PRIMARY KEY(`id`)
                    )
                """)
                
                // Add columns to video_sources table
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `type` INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `api` TEXT")
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `ext` TEXT")
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `jar` TEXT")
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `playerType` INTEGER")
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `searchable` INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `quickSearch` INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE `video_sources` ADD COLUMN `filterable` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `tvbox_sources` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `configUrl` TEXT NOT NULL,
                        `spider` TEXT,
                        `wallpaper` TEXT,
                        `currentSiteId` TEXT,
                        `isCurrent` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sites` (
                        `id` TEXT NOT NULL,
                        `tvBoxSourceId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `baseUrl` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `priority` INTEGER NOT NULL,
                        `type` INTEGER NOT NULL,
                        `api` TEXT,
                        `ext` TEXT,
                        `jar` TEXT,
                        `playerType` INTEGER,
                        `searchable` INTEGER NOT NULL,
                        `quickSearch` INTEGER NOT NULL,
                        `filterable` INTEGER NOT NULL,
                        `categories` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `videos_new` (
                        `id` TEXT NOT NULL,
                        `tvBoxSourceId` TEXT NOT NULL,
                        `siteId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `thumbnailUrl` TEXT,
                        `duration` INTEGER,
                        `description` TEXT,
                        `category` TEXT,
                        `playUrl` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """)

                database.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_tvBoxSourceId_siteId_url` ON `videos_new` (`tvBoxSourceId`, `siteId`, `url`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_category` ON `videos_new` (`category`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_createdAt` ON `videos_new` (`createdAt`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_tvBoxSourceId_siteId` ON `videos_new` (`tvBoxSourceId`, `siteId`)")

                val currentTime = System.currentTimeMillis()
                database.execSQL("""
                    INSERT OR REPLACE INTO `tvbox_sources` (`id`, `name`, `configUrl`, `spider`, `wallpaper`, `currentSiteId`, `isCurrent`, `createdAt`, `updatedAt`)
                    SELECT
                        COALESCE(`jsonConfigUrl`, 'default'),
                        '默认接口源',
                        COALESCE(`jsonConfigUrl`, ''),
                        `spider`,
                        `wallpaper`,
                        `currentSourceId`,
                        1,
                        $currentTime,
                        $currentTime
                    FROM `app_config`
                    WHERE `id` = 1
                """)
                // 不再创建id为'default'的垃圾数据
                // TvBoxSource应该通过解析配置源来创建，而不是手动创建空数据

                database.execSQL("""
                    INSERT OR REPLACE INTO `sites` (
                        `id`, `tvBoxSourceId`, `name`, `baseUrl`, `isEnabled`, `priority`, `type`, `api`, `ext`, `jar`, `playerType`,
                        `searchable`, `quickSearch`, `filterable`, `categories`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`,
                        (SELECT COALESCE(`jsonConfigUrl`, 'default') FROM `app_config` WHERE `id` = 1),
                        `name`,
                        `baseUrl`,
                        `isEnabled`,
                        `priority`,
                        `type`,
                        `api`,
                        `ext`,
                        `jar`,
                        `playerType`,
                        `searchable`,
                        `quickSearch`,
                        `filterable`,
                        NULL,
                        `createdAt`,
                        `updatedAt`
                    FROM `video_sources`
                """)

                database.execSQL("""
                    INSERT OR REPLACE INTO `videos_new` (
                        `id`, `tvBoxSourceId`, `siteId`, `title`, `url`, `thumbnailUrl`, `duration`, `description`, `category`, `playUrl`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`,
                        (SELECT COALESCE(`jsonConfigUrl`, 'default') FROM `app_config` WHERE `id` = 1),
                        COALESCE((SELECT `currentSourceId` FROM `app_config` WHERE `id` = 1), 'default_site'),
                        `title`,
                        `url`,
                        `thumbnailUrl`,
                        `duration`,
                        `description`,
                        `category`,
                        `playUrl`,
                        `createdAt`,
                        `updatedAt`
                    FROM `videos`
                """)

                database.execSQL("DROP TABLE IF EXISTS `categories`")
                database.execSQL("DROP TABLE IF EXISTS `video_sources`")
                database.execSQL("DROP TABLE IF EXISTS `app_config`")
                database.execSQL("DROP TABLE IF EXISTS `videos`")
                database.execSQL("ALTER TABLE `videos_new` RENAME TO `videos`")
            }
        }

        /**
         * Migration from version 4 to 5
         * 为 videos 表添加视频详情字段
         * - playFrom: 播放线路来源
         * - remarks: 备注信息（如：更新至第X集）
         * - year: 年份
         * - area: 地区
         * - actor: 演员
         * - director: 导演
         * - score: 评分
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `videos` ADD COLUMN `playFrom` TEXT")
                database.execSQL("ALTER TABLE `videos` ADD COLUMN `remarks` TEXT")
                database.execSQL("ALTER TABLE `videos` ADD COLUMN `year` TEXT")
                database.execSQL("ALTER TABLE `videos` ADD COLUMN `area` TEXT")
                database.execSQL("ALTER TABLE `videos` ADD COLUMN `actor` TEXT")
                database.execSQL("ALTER TABLE `videos` ADD COLUMN `director` TEXT")
                database.execSQL("ALTER TABLE `videos` ADD COLUMN `score` TEXT")
            }
        }
    }
}
