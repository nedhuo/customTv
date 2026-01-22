package com.nedhuo.customtv.data.repository

import android.util.Log
import com.nedhuo.customtv.data.local.dao.SiteDao
import com.nedhuo.customtv.data.local.dao.TvBoxSourceDao
import com.nedhuo.customtv.data.local.dao.VideoDao
import com.nedhuo.customtv.data.local.entity.TvBoxSourceEntity
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toDomain
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toDomainList
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toEntity
import com.nedhuo.customtv.data.local.mapper.SiteMapper.toEntity
import com.nedhuo.customtv.data.remote.HtmlParser
import com.nedhuo.customtv.data.remote.VideoApiService
import com.nedhuo.customtv.data.remote.parser.ParsingStrategyFactory
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.domain.constant.Constants.DEFAULT_SEARCH_URL
import com.nedhuo.customtv.domain.constant.Constants.UTF_8_ENCODING
import com.nedhuo.customtv.domain.model.ParseResult
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoCategory
import com.nedhuo.customtv.domain.repository.VideoRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 视频仓储实现
 */
@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class VideoRepositoryImpl @Inject constructor(
    private val videoApiService: VideoApiService,
    private val parsingStrategyFactory: ParsingStrategyFactory,
    private val videoDao: VideoDao,
    private val tvBoxSourceDao: TvBoxSourceDao,
    private val siteDao: SiteDao,
    // 保留旧的 parser 以兼容（如果需要）或直接移除
    private val htmlParser: HtmlParser // 用于 parseVideoDetail 和 searchVideos
) : VideoRepository {

    companion object {
        private const val TAG = "VideoRepository"
    }

    override suspend fun parseVideoList(url: String, page: Int, sourceId: String?): ParseResult? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "开始解析: $url (page: $page)")
                val fullUrl = buildFullUrl(url, page)
                Log.d(TAG, "请求 URL: $fullUrl")
                val content = videoApiService.getPage(fullUrl)
                Log.d(TAG, "获取内容成功, 长度: ${content.length}")
                
                // 使用工厂模式获取策略并解析
                val result = parsingStrategyFactory.parse(content, fullUrl)
                
                when (result) {
                    is ParsingResult.Config -> {
                        Log.d(TAG, "检测到配置源, 包含 ${result.sources.size} 个视频源")
                        val tvBoxSourceId = url
                        val defaultSiteId = result.sources.firstOrNull()?.id
                        tvBoxSourceDao.insertSource(
                            TvBoxSourceEntity(
                                id = tvBoxSourceId,
                                name = "默认接口源",
                                configUrl = tvBoxSourceId,
                                spider = result.spider,
                                wallpaper = result.wallpaper,
                                currentSiteId = defaultSiteId,
                                isCurrent = true
                            )
                        )
                        tvBoxSourceDao.clearOtherCurrent(tvBoxSourceId)
                        tvBoxSourceDao.setCurrent(tvBoxSourceId)
                        siteDao.deleteSitesBySource(tvBoxSourceId)
                        siteDao.insertSites(result.sources.map { it.toEntity() })
                        tvBoxSourceDao.updateCurrentSiteId(tvBoxSourceId, defaultSiteId)
                        
                        // 返回配置结果
                        ParseResult(
                            sourceUrl = fullUrl,
                            videos = emptyList(),
                            categories = emptyList(),
                            pageInfo = null,
                            isConfig = true
                        )
                    }
                    is ParsingResult.Content -> {
                        val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
                        val tvBoxSourceId = currentTvBoxSource?.id ?: "default"
                        val siteId = sourceId ?: currentTvBoxSource?.currentSiteId ?: return@withContext null
                        val parseResult = result.result.copy(sourceUrl = fullUrl)
                        Log.d(TAG, "解析成功, 找到 ${parseResult.videos.size} 个视频")
                        saveVideosToDatabase(parseResult, tvBoxSourceId, siteId)
                        parseResult
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "解析失败", e)
                null
            }
        }
    }

    override suspend fun fetchVideosForCurrentSource(page: Int): ParseResult? {
        return withContext(Dispatchers.IO) {
            val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync() ?: return@withContext null
            val currentSiteId = currentTvBoxSource.currentSiteId ?: return@withContext null
            val site = siteDao.getSiteById(currentSiteId) ?: return@withContext null
            val baseUrl = site.api ?: site.baseUrl
            val requestUrl = if (page > 1) {
                if (baseUrl.contains("?")) "$baseUrl&pg=$page" else "$baseUrl?pg=$page"
            } else baseUrl
            parseVideoList(requestUrl, page, currentSiteId)
        }
    }

    private fun buildFullUrl(url: String, page: Int): String {
        return if (page > 1) {
            if (url.contains("?")) "$url&page=$page" else "$url?page=$page"
        } else url
    }

    private suspend fun saveVideosToDatabase(result: ParseResult, tvBoxSourceId: String, siteId: String) {
        Log.d(TAG, "开始保存 ${result.videos.size} 个视频到数据库")
        
        videoDao.deleteVideosBySite(tvBoxSourceId, siteId)
        
        val videoEntities = result.videos.map { it.toEntity(tvBoxSourceId, siteId) }
        videoDao.insertVideos(videoEntities)
        Log.d(TAG, "视频保存完成")
    }

    override suspend fun parseVideoDetail(videoUrl: String): Video? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "解析视频详情: $videoUrl")
                val html = videoApiService.getPage(videoUrl)
                val video = htmlParser.parseVideoDetail(html, videoUrl)
                val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
                val tvBoxSourceId = currentTvBoxSource?.id
                val siteId = currentTvBoxSource?.currentSiteId
                if (!tvBoxSourceId.isNullOrBlank() && !siteId.isNullOrBlank()) {
                    videoDao.insertVideo(video.toEntity(tvBoxSourceId, siteId))
                }
                Log.d(TAG, "视频详情保存成功: ${video.title}")
                video
            } catch (e: Exception) {
                Log.e(TAG, "解析视频详情失败", e)
                null
            }
        }
    }

    override suspend fun searchVideos(keyword: String, page: Int): ParseResult? {
        return withContext(Dispatchers.IO) {
            try {
                val encodedKeyword = java.net.URLEncoder.encode(keyword, UTF_8_ENCODING)
                val searchUrl = "$DEFAULT_SEARCH_URL?wd=$encodedKeyword&page=$page"
                Log.d(TAG, "搜索: $keyword, URL: $searchUrl")
                val html = videoApiService.getPage(searchUrl)
                htmlParser.parseSearchResults(html, searchUrl, keyword)
            } catch (e: Exception) {
                Log.e(TAG, "搜索失败", e)
                null
            }
        }
    }

    override fun getAllVideos(): Flow<List<Video>> =
        tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            val siteId = tvBoxSource?.currentSiteId
            if (tvBoxSource == null || siteId.isNullOrBlank()) return@flatMapLatest flowOf(emptyList())
            videoDao.getVideosBySite(tvBoxSource.id, siteId).map { it.toDomainList() }
        }

    override fun getVideosByCategory(category: String): Flow<List<Video>> =
        tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            val siteId = tvBoxSource?.currentSiteId
            if (tvBoxSource == null || siteId.isNullOrBlank()) return@flatMapLatest flowOf(emptyList())
            videoDao.getVideosByCategory(tvBoxSource.id, siteId, category).map { it.toDomainList() }
        }

    override suspend fun getVideoById(id: String): Video? {
        return withContext(Dispatchers.IO) {
            videoDao.getVideoById(id)?.toDomain()
        }
    }

    override suspend fun saveVideo(video: Video) {
        withContext(Dispatchers.IO) {
            val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
            val tvBoxSourceId = currentTvBoxSource?.id
            val siteId = currentTvBoxSource?.currentSiteId
            if (!tvBoxSourceId.isNullOrBlank() && !siteId.isNullOrBlank()) {
                videoDao.insertVideo(video.toEntity(tvBoxSourceId, siteId))
            }
        }
    }

    override suspend fun deleteVideo(id: String) {
        withContext(Dispatchers.IO) {
            videoDao.deleteVideoById(id)
        }
    }

    override fun getAllCategories(): Flow<List<VideoCategory>> {
        return tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            val siteId = tvBoxSource?.currentSiteId
            if (tvBoxSource == null || siteId.isNullOrBlank()) return@flatMapLatest flowOf(emptyList())
            videoDao.getAllCategories(tvBoxSource.id, siteId).map { categories ->
                categories.map { name -> VideoCategory(id = name, name = name, url = "", description = null) }
            }
        }
    }
}
