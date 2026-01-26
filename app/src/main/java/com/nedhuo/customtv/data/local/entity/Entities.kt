package com.nedhuo.customtv.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["tvBoxSourceId", "siteId", "url"]),
        Index(value = ["category"]),
        Index(value = ["createdAt"]),
        Index(value = ["tvBoxSourceId", "siteId"])
    ]
)
data class VideoEntity(
    @PrimaryKey
    val id: String,
    val tvBoxSourceId: String,
    val siteId: String,
    val title: String,
    val url: String,
    val thumbnailUrl: String?,
    val duration: Long?,
    val description: String?,
    val category: String?,
    val playUrl: String?,
    val playFrom: String? = null,
    val remarks: String? = null,
    val year: String? = null,
    val area: String? = null,
    val actor: String? = null,
    val director: String? = null,
    val score: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tvbox_sources",
    indices = [
        Index(value = ["configUrl"], unique = true),
        Index(value = ["isCurrent"])
    ]
)
data class TvBoxSourceEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val configUrl: String,
    val spider: String?,
    val wallpaper: String?,
    val currentSiteId: String?,
    val isCurrent: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sites",
    indices = [
        Index(value = ["tvBoxSourceId"]),
        Index(value = ["tvBoxSourceId", "isEnabled"]),
        Index(value = ["tvBoxSourceId", "priority"])
    ]
)
data class SiteEntity(
    @PrimaryKey
    val id: String,
    val tvBoxSourceId: String,
    val name: String,
    val baseUrl: String,
    val isEnabled: Boolean = true,
    val priority: Int = 0,

    val type: Int = 0,
    val api: String? = null,
    val ext: String? = null,
    val jar: String? = null,
    val playerType: Int? = null,
    val searchable: Int = 0,
    val quickSearch: Int = 0,
    val filterable: Int = 0,
    val categories: List<String>? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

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
