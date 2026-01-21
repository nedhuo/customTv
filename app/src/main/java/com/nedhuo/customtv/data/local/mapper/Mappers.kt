package com.nedhuo.customtv.data.local.mapper

import com.nedhuo.customtv.data.local.entity.*
import com.nedhuo.customtv.domain.model.*

/**
 * 领域模型和数据库实体之间的映射器
 */
object VideoMapper {
    fun VideoEntity.toDomain(): Video = Video(
        id = id,
        title = title,
        url = url,
        thumbnailUrl = thumbnailUrl,
        duration = duration,
        description = description,
        category = category,
        playUrl = playUrl,
        sourceUrl = sourceUrl,
        createdAt = createdAt
    )

    fun Video.toEntity(): VideoEntity = VideoEntity(
        id = id,
        title = title,
        url = url,
        thumbnailUrl = thumbnailUrl,
        duration = duration,
        description = description,
        category = category,
        playUrl = playUrl,
        sourceUrl = sourceUrl,
        createdAt = createdAt
    )

    fun List<VideoEntity>.toDomainList(): List<Video> = map { it.toDomain() }
}

/**
 * 分类实体映射器
 */
object CategoryMapper {
    fun CategoryEntity.toDomain(): VideoCategory = VideoCategory(
        id = id,
        name = name,
        url = url,
        description = description,
        parentId = parentId,
        sortOrder = sortOrder
    )

    fun VideoCategory.toEntity(): CategoryEntity = CategoryEntity(
        id = id,
        name = name,
        url = url,
        description = description,
        parentId = parentId,
        sortOrder = sortOrder
    )

    fun List<CategoryEntity>.toDomainList(): List<VideoCategory> = map { it.toDomain() }
}

/**
 * 下载任务实体映射器
 */
object DownloadMapper {
    fun DownloadEntity.toDomain(): DownloadTask = DownloadTask(
        id = id,
        videoId = videoId,
        videoTitle = videoTitle,
        videoUrl = videoUrl,
        playUrl = playUrl,
        thumbnailUrl = thumbnailUrl,
        downloadUrl = downloadUrl,
        filePath = filePath,
        progress = progress,
        status = DownloadStatus.valueOf(status),
        fileSize = fileSize,
        downloadedSize = downloadedSize,
        errorMessage = errorMessage,
        createdAt = createdAt,
        completedAt = completedAt
    )

    fun DownloadTask.toEntity(): DownloadEntity = DownloadEntity(
        id = id,
        videoId = videoId,
        videoTitle = videoTitle,
        videoUrl = videoUrl,
        playUrl = playUrl,
        thumbnailUrl = thumbnailUrl,
        downloadUrl = downloadUrl,
        filePath = filePath,
        progress = progress,
        status = status.name,
        fileSize = fileSize,
        downloadedSize = downloadedSize,
        errorMessage = errorMessage,
        createdAt = createdAt,
        completedAt = completedAt
    )

    fun List<DownloadEntity>.toDomainList(): List<DownloadTask> = map { it.toDomain() }
}

/**
 * 播放历史实体映射器
 */
object PlaybackHistoryMapper {
    fun PlaybackHistoryEntity.toDomain(): PlaybackHistory = PlaybackHistory(
        id = id,
        videoId = videoId,
        videoTitle = videoTitle,
        playUrl = playUrl,
        thumbnailUrl = thumbnailUrl,
        progress = progress,
        duration = duration,
        lastPlayedAt = lastPlayedAt
    )

    fun PlaybackHistory.toEntity(): PlaybackHistoryEntity = PlaybackHistoryEntity(
        id = id,
        videoId = videoId,
        videoTitle = videoTitle,
        playUrl = playUrl,
        thumbnailUrl = thumbnailUrl,
        progress = progress,
        duration = duration,
        lastPlayedAt = lastPlayedAt
    )

    fun List<PlaybackHistoryEntity>.toDomainList(): List<PlaybackHistory> = map { it.toDomain() }
}

/**
 * 视频源实体映射器
 */
object VideoSourceMapper {
    fun VideoSourceEntity.toDomain(): VideoSource = VideoSource(
        id = id,
        name = name,
        baseUrl = baseUrl,
        isEnabled = isEnabled,
        priority = priority,
        parsingStatus = parseStatusToDomain(parsingStatus),
        lastParsedAt = lastParsedAt,
        lastErrorMessage = lastErrorMessage,
        videoCount = videoCount,
        parseProgress = parseProgressToDomain()
    )

    fun VideoSource.toEntity(createdAt: Long = System.currentTimeMillis(), updatedAt: Long = System.currentTimeMillis()): VideoSourceEntity = VideoSourceEntity(
        id = id,
        name = name,
        baseUrl = baseUrl,
        isEnabled = isEnabled,
        priority = priority,
        parsingStatus = parsingStatus.name,
        lastParsedAt = lastParsedAt,
        lastErrorMessage = lastErrorMessage,
        videoCount = videoCount,
        parseProgressStep = parseProgress?.currentStep,
        parseProgressValue = parseProgress?.progress ?: 0f,
        parseProgressCurrent = parseProgress?.currentCount ?: 0,
        parseProgressTotal = parseProgress?.totalCount ?: 0,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    fun List<VideoSourceEntity>.toDomainList(): List<VideoSource> = map { it.toDomain() }

    private fun parseStatusToDomain(status: String): ParsingStatus {
        return try {
            ParsingStatus.valueOf(status)
        } catch (e: Exception) {
            ParsingStatus.IDLE
        }
    }

    private fun VideoSourceEntity.parseProgressToDomain(): ParseProgress? {
        if (parseProgressStep == null) return null
        return ParseProgress(
            currentStep = parseProgressStep,
            progress = parseProgressValue,
            currentCount = parseProgressCurrent,
            totalCount = parseProgressTotal
        )
    }
}
