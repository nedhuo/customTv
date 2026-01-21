package com.nedhuo.customtv.data.repository

import android.util.Log
import com.nedhuo.customtv.data.local.dao.CategoryDao
import com.nedhuo.customtv.data.local.dao.VideoDao
import com.nedhuo.customtv.data.local.dao.VideoSourceDao
import com.nedhuo.customtv.data.local.entity.CategoryEntity
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toDomain
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toDomainList
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toEntity
import com.nedhuo.customtv.data.remote.HtmlParser
import com.nedhuo.customtv.data.remote.VideoApiService
import com.nedhuo.customtv.domain.constant.Constants.DEFAULT_SEARCH_URL
import com.nedhuo.customtv.domain.constant.Constants.UTF_8_ENCODING
import com.nedhuo.customtv.domain.model.ParseProgress
import com.nedhuo.customtv.domain.model.ParseResult
import com.nedhuo.customtv.domain.model.ParsingStatus
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoCategory
import com.nedhuo.customtv.domain.repository.VideoRepository
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 视频仓储实现
 */
@Singleton
class VideoRepositoryImpl @Inject constructor(
    private val videoApiService: VideoApiService,
    private val htmlParser: HtmlParser,
    private val videoDao: VideoDao,
    private val categoryDao: CategoryDao,
    private val videoSourceDao: VideoSourceDao,
    private val videoSourceRepository: VideoSourceRepository
) : VideoRepository {

    companion object {
        private const val TAG = "VideoRepository"
    }

    override suspend fun parseVideoList(url: String, page: Int, sourceId: String?): ParseResult? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "开始解析: $url (page: $page)")
                updateParsingStatusToParsing(sourceId)
                val fullUrl = buildFullUrl(url, page)
                Log.d(TAG, "请求 URL: $fullUrl")
                updateParsingProgressToFetching(sourceId)
                val html = videoApiService.getPage(fullUrl)
                Log.d(TAG, "获取 HTML 成功, 长度: ${html.length}")
                updateParsingProgressToParsing(sourceId)
                val result = htmlParser.parseVideoList(html, fullUrl)
                Log.d(TAG, "解析成功, 找到 ${result.videos.size} 个视频, ${result.categories.size} 个分类")
                saveVideosToDatabase(result, sourceId)
                saveCategoriesToDatabase(result, sourceId)
                markParsingSuccess(sourceId, result.videos.size)
                result
            } catch (e: Exception) {
                Log.e(TAG, "解析失败", e)
                markParsingFailed(sourceId, e)
                null
            }
        }
    }

    private fun updateParsingStatusToParsing(sourceId: String?) {
        sourceId?.let {
            Log.d(TAG, "更新状态为 PARSING, sourceId: $it")
            videoSourceRepository.updateParsingStatus(it, ParsingStatus.PARSING)
            videoSourceRepository.updateParsingProgress(it, ParseProgress("正在获取页面...", 0.1f))
        }
    }

    private fun updateParsingProgressToFetching(sourceId: String?) {
        sourceId?.let {
            videoSourceRepository.updateParsingProgress(it, ParseProgress("正在获取 HTML...", 0.2f))
        }
    }

    private fun updateParsingProgressToParsing(sourceId: String?) {
        sourceId?.let {
            videoSourceRepository.updateParsingProgress(it, ParseProgress("正在解析视频列表...", 0.4f))
        }
    }

    private fun buildFullUrl(url: String, page: Int): String {
        return if (page > 1) {
            if (url.contains("?")) "$url&page=$page" else "$url?page=$page"
        } else url
    }

    private suspend fun saveVideosToDatabase(result: ParseResult, sourceId: String?) {
        sourceId?.let {
            videoSourceRepository.updateParsingProgress(
                it,
                ParseProgress("正在保存视频...", 0.6f, 0, result.videos.size)
            )
        }
        Log.d(TAG, "开始保存 ${result.videos.size} 个视频到数据库")
        val videoEntities = result.videos.map { it.toEntity() }
        videoDao.insertVideos(videoEntities)
        Log.d(TAG, "视频保存完成")
    }

    private suspend fun saveCategoriesToDatabase(result: ParseResult, sourceId: String?) {
        sourceId?.let {
            videoSourceRepository.updateParsingProgress(it, ParseProgress("正在保存分类...", 0.8f))
        }
        val categoryEntities = result.categories.map {
            CategoryEntity(it.id, it.name, it.description, it.parentId, it.sortOrder)
        }
        categoryDao.insertCategories(categoryEntities)
        Log.d(TAG, "分类保存完成, 共 ${categoryEntities.size} 个")
    }

    private suspend fun markParsingSuccess(sourceId: String?, videoCount: Int) {
        sourceId?.let {
            videoSourceRepository.markParsingSuccess(it, videoCount)
            Log.d(TAG, "标记解析成功, 视频数: $videoCount")
        }
    }

    private suspend fun markParsingFailed(sourceId: String?, error: Exception) {
        sourceId?.let {
            val errorMessage = error.localizedMessage ?: "未知错误: ${error.javaClass.simpleName}"
            Log.e(TAG, "标记解析失败: $errorMessage")
            videoSourceRepository.markParsingFailed(it, errorMessage)
        }
    }

    override suspend fun parseVideoDetail(videoUrl: String): Video? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "解析视频详情: $videoUrl")
                val html = videoApiService.getPage(videoUrl)
                val video = htmlParser.parseVideoDetail(html, videoUrl)
                videoDao.insertVideo(video.toEntity())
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
        videoDao.getAllVideos().map { it.toDomainList() }

    override fun getVideosByCategory(category: String): Flow<List<Video>> =
        videoDao.getVideosByCategory(category).map { it.toDomainList() }

    override suspend fun getVideoById(id: String): Video? {
        return withContext(Dispatchers.IO) {
            videoDao.getVideoById(id)?.toDomain()
        }
    }

    override suspend fun saveVideo(video: Video) {
        withContext(Dispatchers.IO) {
            videoDao.insertVideo(video.toEntity())
        }
    }

    override suspend fun deleteVideo(id: String) {
        withContext(Dispatchers.IO) {
            videoDao.deleteVideoById(id)
        }
    }

    override fun getAllCategories(): Flow<List<VideoCategory>> {
        return categoryDao.getAllCategories().map { entities ->
            entities.map { entity -> VideoCategory(entity.id, entity.name, entity.description, entity.parentId, entity.sortOrder) }
        }
    }
}
