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
    suspend fun fetchVideosForCurrentSource(page: Int = 1): ParseResult?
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
    
    fun getCurrentSource(): Flow<VideoSource?>
    suspend fun updateCurrentSource(id: String)
    suspend fun updateTvBoxConfig(spider: String?, wallpaper: String?, jsonConfigUrl: String?)
    
    /**
     * 获取当前配置源下的所有启用站点
     * 
     * 【用途】
     * - HomeFragment切换站点弹窗显示站点列表
     * 
     * 【返回】
     * - 当前配置源（TvBoxSource）下的所有启用站点
     * - 如果没有当前配置源，返回空列表
     */
    fun getEnabledSitesForCurrentTvBoxSource(): Flow<List<VideoSource>>
    
    /**
     * 清理垃圾数据
     * 删除无效的站点和TvBoxSource数据
     */
    suspend fun cleanupInvalidData()
}
