package com.nedhuo.customtv.domain.repository

import com.nedhuo.customtv.domain.model.*
import kotlinx.coroutines.flow.Flow

/**
 * 视频解析操作的仓储接口
 */
interface VideoRepository {
    suspend fun parseVideoList(url: String, page: Int = 1, sourceId: String? = null): ParseResult?
    suspend fun parseVideoDetail(videoUrl: String): Video?
    suspend fun searchVideos(keyword: String, page: Int = 1): ParseResult?
    fun getAllVideos(): Flow<List<Video>>
    fun getVideosByCategory(category: String): Flow<List<Video>>
    suspend fun getVideoById(id: String): Video?
    suspend fun saveVideo(video: Video)
    suspend fun deleteVideo(id: String)
    fun getAllCategories(): Flow<List<VideoCategory>>
}

/**
 * 视频源操作的仓储接口
 */
interface VideoSourceRepository {
    fun getAllSources(): Flow<List<VideoSource>>
    fun getEnabledSources(): Flow<List<VideoSource>>
    suspend fun getSourceById(id: String): VideoSource?
    suspend fun getDefaultSource(): VideoSource?
    suspend fun addSource(source: VideoSource)
    suspend fun updateSource(source: VideoSource)
    suspend fun deleteSource(id: String)
    suspend fun setSourceEnabled(id: String, enabled: Boolean)
    suspend fun hasSources(): Boolean

    suspend fun updateParsingStatus(id: String, status: ParsingStatus)
    suspend fun updateParsingProgress(id: String, progress: ParseProgress)
    suspend fun incrementVideoCount(id: String, count: Int = 1)
    suspend fun markParsingSuccess(id: String, videoCount: Int)
    suspend fun markParsingFailed(id: String, errorMessage: String)
}
