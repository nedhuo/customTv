package com.nedhuo.customtv.data.local

import android.util.Log
import com.nedhuo.customtv.data.local.dao.*
import com.nedhuo.customtv.data.local.entity.*
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoSource
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toEntity
import com.nedhuo.customtv.data.local.mapper.SiteMapper.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 统一的数据库操作类
 * 
 * 【核心职责】
 * 1. 封装常用的数据库操作，提供统一的接口
 * 2. 统一记录数据库操作的日志
 * 3. 简化数据库操作的调用
 * 4. 提供示例数据输出，便于调试
 * 
 * 【设计原则】
 * - 所有数据库操作都记录日志
 * - 批量操作时输出进度和示例数据
 * - 错误操作记录详细错误信息
 * - 查询操作输出结果数量
 * 
 * 【使用场景】
 * - Repository 层统一使用此类的接口
 * - 避免直接调用 DAO，统一日志管理
 */
@Singleton
class DatabaseHelper @Inject constructor(
    private val videoDao: VideoDao,
    private val siteDao: SiteDao,
    private val tvBoxSourceDao: TvBoxSourceDao,
    private val downloadDao: DownloadDao,
    private val playbackHistoryDao: PlaybackHistoryDao
) {

    companion object {
        private const val TAG = "DatabaseHelper"
    }

    // ==================== 视频相关操作 ====================

    /**
     * 保存视频列表到数据库
     * 
     * 【操作流程】
     * 1. 删除该站点下的旧视频（避免重复）
     * 2. 批量插入新视频
     * 3. 输出保存结果和示例数据
     */
    suspend fun saveVideos(videos: List<Video>, tvBoxSourceId: String, siteId: String) {
        Log.d(TAG, "【保存视频】开始保存 ${videos.size} 个视频，TvBoxSource: $tvBoxSourceId, 站点: $siteId")
        
        try {
            // 步骤1: 删除旧视频
            Log.d(TAG, "【保存视频】删除旧视频")
            videoDao.deleteVideosBySite(tvBoxSourceId, siteId)
            Log.d(TAG, "【保存视频】旧视频已删除")
            
            // 步骤2: 转换并插入新视频
            Log.d(TAG, "【保存视频】开始转换并插入视频实体")
            val videoEntities = videos.map { it.toEntity(tvBoxSourceId, siteId) }
            
            // 分批插入（每批100个）
            val batchSize = 100
            videoEntities.chunked(batchSize).forEachIndexed { index, batch ->
                videoDao.insertVideos(batch)
                Log.d(TAG, "【保存视频】已插入第 ${index + 1} 批，${batch.size} 个视频")
            }
            
            Log.i(TAG, "【保存视频】完成，共保存 ${videoEntities.size} 个视频")
            
            // 输出前5个视频的示例数据
            videoEntities.take(5).forEachIndexed { index, entity ->
                Log.d(TAG, "【保存视频示例 ${index + 1}】ID: ${entity.id}, 标题: ${entity.title}, 分类: ${entity.category}, URL: ${entity.url}")
            }
            if (videoEntities.size > 5) {
                Log.d(TAG, "【保存视频】... 还有 ${videoEntities.size - 5} 个视频未显示")
            }
        } catch (e: Exception) {
            Log.e(TAG, "【保存视频失败】TvBoxSource: $tvBoxSourceId, 站点: $siteId, 错误: ${e.message}", e)
            throw e
        }
    }

    /**
     * 获取站点的视频列表（Flow）
     */
    fun getVideosBySite(tvBoxSourceId: String, siteId: String): Flow<List<VideoEntity>> {
        Log.d(TAG, "【获取视频】TvBoxSource: $tvBoxSourceId, 站点: $siteId")
        return videoDao.getVideosBySite(tvBoxSourceId, siteId)
    }

    /**
     * 获取分类的视频列表（Flow）
     */
    fun getVideosByCategory(tvBoxSourceId: String, siteId: String, category: String): Flow<List<VideoEntity>> {
        Log.d(TAG, "【获取分类视频】TvBoxSource: $tvBoxSourceId, 站点: $siteId, 分类: $category")
        return videoDao.getVideosByCategory(tvBoxSourceId, siteId, category)
    }

    /**
     * 根据ID获取视频
     */
    suspend fun getVideoById(id: String): VideoEntity? {
        Log.d(TAG, "【获取视频】根据ID: $id")
        val video = videoDao.getVideoById(id)
        if (video != null) {
            Log.d(TAG, "【获取视频】找到视频: ${video.title}")
        } else {
            Log.w(TAG, "【获取视频】未找到视频: $id")
        }
        return video
    }

    /**
     * 搜索视频
     */
    fun searchVideos(keyword: String): Flow<List<VideoEntity>> {
        Log.d(TAG, "【搜索视频】关键词: $keyword")
        return videoDao.searchVideos(keyword)
    }

    /**
     * 获取所有分类（Flow）
     */
    fun getAllCategories(tvBoxSourceId: String, siteId: String): Flow<List<String>> {
        Log.d(TAG, "【获取分类】TvBoxSource: $tvBoxSourceId, 站点: $siteId")
        return videoDao.getAllCategories(tvBoxSourceId, siteId)
    }

    /**
     * 获取视频总数
     */
    suspend fun getVideoCount(): Int {
        val count = videoDao.getVideoCount()
        Log.d(TAG, "【视频总数】$count 个视频")
        return count
    }

    // ==================== 站点相关操作 ====================

    /**
     * 保存站点列表到数据库
     * 
     * 【操作流程】
     * 1. 删除该TvBoxSource下的旧站点
     * 2. 批量插入新站点
     * 3. 输出保存结果和示例数据
     */
    suspend fun saveSites(sites: List<VideoSource>, tvBoxSourceId: String) {
        Log.d(TAG, "【保存站点】开始保存 ${sites.size} 个站点，TvBoxSource: $tvBoxSourceId")
        
        try {
            // 步骤1: 删除旧站点
            Log.d(TAG, "【保存站点】删除旧站点")
            siteDao.deleteSitesBySource(tvBoxSourceId)
            Log.d(TAG, "【保存站点】旧站点已删除")
            
            // 步骤2: 转换并插入新站点
            Log.d(TAG, "【保存站点】开始转换并插入站点实体")
            val siteEntities = sites.map { it.toEntity() }
            siteDao.insertSites(siteEntities)
            
            Log.i(TAG, "【保存站点】完成，共保存 ${siteEntities.size} 个站点")
            
            // 输出前5个站点的示例数据
            siteEntities.take(5).forEachIndexed { index, entity ->
                Log.d(TAG, "【保存站点示例 ${index + 1}】ID: ${entity.id}, 名称: ${entity.name}, baseUrl: ${entity.baseUrl}, api: ${entity.api}, 启用: ${entity.isEnabled}")
            }
            if (siteEntities.size > 5) {
                Log.d(TAG, "【保存站点】... 还有 ${siteEntities.size - 5} 个站点未显示")
            }
        } catch (e: Exception) {
            Log.e(TAG, "【保存站点失败】TvBoxSource: $tvBoxSourceId, 错误: ${e.message}", e)
            throw e
        }
    }

    /**
     * 获取TvBoxSource下的所有站点（Flow）
     */
    fun getAllSites(tvBoxSourceId: String): Flow<List<SiteEntity>> {
        Log.d(TAG, "【获取站点】TvBoxSource: $tvBoxSourceId")
        return siteDao.getAllSites(tvBoxSourceId)
    }

    /**
     * 获取启用的站点列表（Flow）
     */
    fun getEnabledSites(tvBoxSourceId: String): Flow<List<SiteEntity>> {
        Log.d(TAG, "【获取启用站点】TvBoxSource: $tvBoxSourceId")
        return siteDao.getEnabledSites(tvBoxSourceId)
    }

    /**
     * 根据ID获取站点
     */
    suspend fun getSiteById(id: String): SiteEntity? {
        Log.d(TAG, "【获取站点】根据ID: $id")
        val site = siteDao.getSiteById(id)
        if (site != null) {
            Log.d(TAG, "【获取站点】找到站点: ${site.name}, baseUrl: ${site.baseUrl}")
        } else {
            Log.w(TAG, "【获取站点】未找到站点: $id")
        }
        return site
    }

    /**
     * 设置站点启用状态
     */
    suspend fun setSiteEnabled(id: String, enabled: Boolean) {
        Log.d(TAG, "【设置站点状态】ID: $id, 启用: $enabled")
        siteDao.setSiteEnabled(id, enabled)
        Log.d(TAG, "【设置站点状态】完成")
    }

    // ==================== TvBoxSource相关操作 ====================

    /**
     * 保存TvBoxSource到数据库
     */
    suspend fun saveTvBoxSource(source: TvBoxSourceEntity) {
        Log.d(TAG, "【保存TvBoxSource】ID: ${source.id}, 名称: ${source.name}, configUrl: ${source.configUrl}, 当前站点: ${source.currentSiteId}")
        try {
            tvBoxSourceDao.insertSource(source)
            Log.i(TAG, "【保存TvBoxSource】完成")
        } catch (e: Exception) {
            Log.e(TAG, "【保存TvBoxSource失败】ID: ${source.id}, 错误: ${e.message}", e)
            throw e
        }
    }

    /**
     * 获取当前TvBoxSource（Flow）
     */
    fun getCurrentTvBoxSource(): Flow<TvBoxSourceEntity?> {
        Log.d(TAG, "【获取当前TvBoxSource】")
        return tvBoxSourceDao.getCurrentSource()
    }

    /**
     * 获取当前TvBoxSource（同步）
     */
    suspend fun getCurrentTvBoxSourceSync(): TvBoxSourceEntity? {
        Log.d(TAG, "【获取当前TvBoxSource（同步）】")
        val source = tvBoxSourceDao.getCurrentSourceSync()
        if (source != null) {
            Log.d(TAG, "【获取当前TvBoxSource】找到: ${source.name}, ID: ${source.id}, 当前站点: ${source.currentSiteId}")
        } else {
            Log.w(TAG, "【获取当前TvBoxSource】未找到当前源")
        }
        return source
    }

    /**
     * 设置当前TvBoxSource
     */
    suspend fun setCurrentTvBoxSource(id: String) {
        Log.d(TAG, "【设置当前TvBoxSource】ID: $id")
        tvBoxSourceDao.clearOtherCurrent(id)
        tvBoxSourceDao.setCurrent(id)
        Log.i(TAG, "【设置当前TvBoxSource】完成")
    }

    /**
     * 更新当前站点ID
     */
    suspend fun updateCurrentSiteId(tvBoxSourceId: String, siteId: String?) {
        Log.d(TAG, "【更新当前站点ID】TvBoxSource: $tvBoxSourceId, 站点: $siteId")
        tvBoxSourceDao.updateCurrentSiteId(tvBoxSourceId, siteId)
        Log.d(TAG, "【更新当前站点ID】完成")
    }

    /**
     * 获取所有TvBoxSource（Flow）
     */
    fun getAllTvBoxSources(): Flow<List<TvBoxSourceEntity>> {
        Log.d(TAG, "【获取所有TvBoxSource】")
        return tvBoxSourceDao.getAllSources()
    }

    // ==================== 下载相关操作 ====================

    /**
     * 保存下载记录
     */
    suspend fun saveDownload(download: DownloadEntity) {
        Log.d(TAG, "【保存下载】ID: ${download.id}, 视频ID: ${download.videoId}, 状态: ${download.status}, 进度: ${download.progress}%")
        try {
            downloadDao.insertDownload(download)
            Log.d(TAG, "【保存下载】完成")
        } catch (e: Exception) {
            Log.e(TAG, "【保存下载失败】ID: ${download.id}, 错误: ${e.message}", e)
            throw e
        }
    }

    /**
     * 获取所有下载记录（Flow）
     */
    fun getAllDownloads(): Flow<List<DownloadEntity>> {
        Log.d(TAG, "【获取所有下载】")
        return downloadDao.getAllDownloads()
    }

    /**
     * 更新下载进度
     */
    suspend fun updateDownloadProgress(id: String, progress: Int, downloadedSize: Long) {
        Log.d(TAG, "【更新下载进度】ID: $id, 进度: $progress%, 已下载: ${downloadedSize / 1024 / 1024}MB")
        downloadDao.updateProgress(id, progress, downloadedSize)
    }

    /**
     * 更新下载状态
     */
    suspend fun updateDownloadStatus(id: String, status: String, errorMessage: String? = null) {
        Log.d(TAG, "【更新下载状态】ID: $id, 状态: $status, 错误: $errorMessage")
        downloadDao.updateStatus(id, status, errorMessage)
    }

    // ==================== 播放历史相关操作 ====================

    /**
     * 保存播放历史
     */
    suspend fun savePlaybackHistory(history: PlaybackHistoryEntity) {
        Log.d(TAG, "【保存播放历史】视频ID: ${history.videoId}, 进度: ${history.progress}ms")
        try {
            playbackHistoryDao.insertHistory(history)
            Log.d(TAG, "【保存播放历史】完成")
        } catch (e: Exception) {
            Log.e(TAG, "【保存播放历史失败】视频ID: ${history.videoId}, 错误: ${e.message}", e)
            throw e
        }
    }

    /**
     * 获取所有播放历史（Flow）
     */
    fun getAllPlaybackHistory(): Flow<List<PlaybackHistoryEntity>> {
        Log.d(TAG, "【获取所有播放历史】")
        return playbackHistoryDao.getAllHistory()
    }

    /**
     * 更新播放进度
     */
    suspend fun updatePlaybackProgress(videoId: String, progress: Long) {
        Log.d(TAG, "【更新播放进度】视频ID: $videoId, 进度: ${progress / 1000}秒")
        playbackHistoryDao.updateProgress(videoId, progress)
    }

    // ==================== 统计信息 ====================

    /**
     * 获取数据库统计信息
     */
    suspend fun getDatabaseStats(): DatabaseStats {
        Log.d(TAG, "【获取数据库统计】开始")
        val videoCount = videoDao.getVideoCount()
        val downloadCount = downloadDao.getCompletedDownloadsCount()
        val historyCount = playbackHistoryDao.getHistoryCount()
        
        val stats = DatabaseStats(
            videoCount = videoCount,
            downloadCount = downloadCount,
            historyCount = historyCount
        )
        
        Log.i(TAG, "【数据库统计】视频: $videoCount, 下载: $downloadCount, 历史: $historyCount")
        return stats
    }

    /**
     * 数据库统计信息数据类
     */
    data class DatabaseStats(
        val videoCount: Int,
        val downloadCount: Int,
        val historyCount: Int
    )
}
