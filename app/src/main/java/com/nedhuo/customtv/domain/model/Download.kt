package com.nedhuo.customtv.domain.model

/**
 * 下载状态枚举
 */
enum class DownloadStatus {
    PENDING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

/**
 * 下载任务信息
 * @param id 下载任务唯一标识
 * @param videoId 视频唯一标识
 * @param videoTitle 视频标题
 * @param videoUrl 视频页面 URL
 * @param playUrl 播放 URL
 * @param thumbnailUrl 缩略图 URL
 * @param downloadUrl 下载 URL
 * @param filePath 文件路径
 * @param progress 下载进度（0-100）
 * @param status 下载状态
 * @param fileSize 文件大小
 * @param downloadedSize 已下载大小
 * @param errorMessage 错误信息
 * @param createdAt 创建时间戳
 * @param completedAt 完成时间戳
 */
data class DownloadTask(
    val id: String,
    val videoId: String,
    val videoTitle: String,
    val videoUrl: String,
    val playUrl: String,
    val thumbnailUrl: String?,
    val downloadUrl: String,
    val filePath: String?,
    val progress: Int = 0,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val fileSize: Long = 0,
    val downloadedSize: Long = 0,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

/**
 * 缓存视频信息
 * @param id 缓存唯一标识
 * @param videoId 视频唯一标识
 * @param filePath 文件路径
 * @param fileSize 文件大小
 * @param cacheDuration 缓存时长（毫秒）
 * @param createdAt 创建时间戳
 * @param expiresAt 过期时间戳
 */
data class CachedVideo(
    val id: String,
    val videoId: String,
    val filePath: String,
    val fileSize: Long,
    val cacheDuration: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = createdAt + (7 * 24 * 60 * 60 * 1000)
)

/**
 * 播放历史记录
 * @param id 记录唯一标识
 * @param videoId 视频唯一标识
 * @param videoTitle 视频标题
 * @param playUrl 播放 URL
 * @param thumbnailUrl 缩略图 URL
 * @param progress 播放进度（毫秒）
 * @param duration 总时长（毫秒）
 * @param lastPlayedAt 上次播放时间戳
 */
data class PlaybackHistory(
    val id: String,
    val videoId: String,
    val videoTitle: String,
    val playUrl: String,
    val thumbnailUrl: String?,
    val progress: Long,
    val duration: Long,
    val lastPlayedAt: Long = System.currentTimeMillis()
)
