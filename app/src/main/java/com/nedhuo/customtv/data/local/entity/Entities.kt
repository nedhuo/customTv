package com.nedhuo.customtv.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 视频数据 Room 实体
 */
@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["url"], unique = true),
        Index(value = ["category"]),
        Index(value = ["createdAt"])
    ]
)
data class VideoEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val url: String,
    val thumbnailUrl: String?,
    val duration: Long?,
    val description: String?,
    val category: String?,
    val playUrl: String?,
    val sourceUrl: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 视频分类 Room 实体
 */
@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val url: String,
    val description: String?,
    val parentId: String?,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 下载任务 Room 实体
 */
@Entity(
    tableName = "downloads",
    indices = [
        Index(value = ["videoId"], unique = true),
        Index(value = ["status"]),
        Index(value = ["createdAt"])
    ]
)
data class DownloadEntity(
    @PrimaryKey
    val id: String,
    val videoId: String,
    val videoTitle: String,
    val videoUrl: String,
    val playUrl: String,
    val thumbnailUrl: String?,
    val downloadUrl: String,
    val filePath: String?,
    val progress: Int = 0,
    val status: String = "PENDING",
    val fileSize: Long = 0,
    val downloadedSize: Long = 0,
    val errorMessage: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long?
)

/**
 * 播放历史 Room 实体
 */
@Entity(
    tableName = "playback_history",
    indices = [
        Index(value = ["videoId"], unique = true),
        Index(value = ["lastPlayedAt"])
    ]
)
data class PlaybackHistoryEntity(
    @PrimaryKey
    val id: String,
    val videoId: String,
    val videoTitle: String,
    val playUrl: String,
    val thumbnailUrl: String?,
    val progress: Long = 0,
    val duration: Long = 0,
    val lastPlayedAt: Long = System.currentTimeMillis()
)

/**
 * 视频源 Room 实体
 */
@Entity(
    tableName = "video_sources",
    indices = [Index(value = ["id"], unique = true)]
)
data class VideoSourceEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val baseUrl: String,
    val isEnabled: Boolean = true,
    val priority: Int = 0,
    val parsingStatus: String = "IDLE",
    val lastParsedAt: Long? = null,
    val lastErrorMessage: String? = null,
    val videoCount: Int = 0,
    val parseProgressStep: String? = null,
    val parseProgressValue: Float = 0f,
    val parseProgressCurrent: Int = 0,
    val parseProgressTotal: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
