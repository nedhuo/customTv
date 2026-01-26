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
 * 
 * 【核心职责】
 * 1. 解析视频列表（支持TvBox配置、CMS JSON、HTML三种格式）
 * 2. 解析视频详情
 * 3. 搜索视频
 * 4. 管理视频数据的数据库操作
 * 
 * 【数据流向】
 * 网络请求 → 解析策略工厂 → 具体解析策略 → 数据模型 → 数据库存储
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

    /**
     * 【核心方法】解析视频列表
     * 
     * 【调用链】
     * InitializeDefaultSourceUseCase → parseVideoList(配置URL) → 解析TvBox配置 → 保存站点
     * VideoListViewModel.switchSource() → parseCurrentSiteData() → parseVideoList(站点URL) → 解析视频内容 → 保存视频
     * 
     * 【解析流程】
     * 1. 网络请求获取内容
     * 2. 通过 ParsingStrategyFactory 自动选择合适的解析策略（TvBox配置/CMS JSON/HTML）
     * 3. 根据解析结果类型：
     *    - Config: 保存TvBoxSource和站点列表到数据库
     *    - Content: 保存视频列表到数据库
     * 
     * 【参数说明】
     * @param url 要解析的URL（可能是配置源URL或站点API URL）
     * @param page 页码（用于分页）
     * @param sourceId 站点ID（可选，用于标识视频属于哪个站点）
     * 
     * 【返回值】
     * - ParseResult.isConfig = true: 表示这是TvBox配置解析结果，videos为空
     * - ParseResult.isConfig = false: 表示这是视频内容解析结果，包含视频列表
     * - null: 解析失败（网络错误、格式错误等）
     */
    override suspend fun parseVideoList(url: String, page: Int, sourceId: String?): ParseResult? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "【解析开始】URL: $url, 页码: $page, 站点ID: $sourceId")
                val fullUrl = buildFullUrl(url, page)
                Log.d(TAG, "【网络请求】完整URL: $fullUrl")
                
                // 步骤1: 网络请求获取内容
                val content = videoApiService.getPage(fullUrl)
                Log.d(TAG, "【网络响应】内容长度: ${content.length} 字符")
                
                // 步骤2: 通过工厂模式自动选择合适的解析策略
                // 策略选择优先级: TvBoxConfig → CMS JSON → HTML
                val result = parsingStrategyFactory.parse(content, fullUrl)
                
                when (result) {
                    // 【分支1】TvBox配置解析结果
                    // 触发场景: 解析 Constants.DEFAULT_TVBOX_CONFIG_URL 时
                    is ParsingResult.Config -> {
                        Log.i(TAG, "【配置解析】检测到TvBox配置源，包含 ${result.sources.size} 个站点")
                        val tvBoxSourceId = url // 使用配置URL作为TvBoxSource的ID
                        val defaultSiteId = result.sources.firstOrNull()?.id // 取第一个站点作为默认站点
                        Log.d(TAG, "【配置解析】TvBoxSource ID: $tvBoxSourceId, 默认站点ID: $defaultSiteId")
                        
                        // 步骤3.1: 保存TvBoxSource到数据库
                        Log.d(TAG, "【数据库操作】开始保存TvBoxSource到数据库")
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
                        Log.d(TAG, "【数据库操作】TvBoxSource已插入，spider: ${result.spider}, wallpaper: ${result.wallpaper}")
                        
                        // 确保只有当前TvBoxSource被标记为isCurrent
                        tvBoxSourceDao.clearOtherCurrent(tvBoxSourceId)
                        tvBoxSourceDao.setCurrent(tvBoxSourceId)
                        Log.d(TAG, "【数据库操作】已设置TvBoxSource为当前源")
                        
                        // 步骤3.2: 删除该TvBoxSource下的旧站点，插入新站点
                        Log.d(TAG, "【数据库操作】开始更新站点列表，删除旧站点")
                        siteDao.deleteSitesBySource(tvBoxSourceId)
                        val siteEntities = result.sources.map { it.toEntity() }
                        siteDao.insertSites(siteEntities)
                        Log.i(TAG, "【数据库保存】已保存 ${siteEntities.size} 个站点到数据库")
                        siteEntities.take(5).forEach { site ->
                            Log.d(TAG, "【站点信息】ID: ${site.id}, 名称: ${site.name}, URL: ${site.baseUrl}")
                        }
                        if (siteEntities.size > 5) {
                            Log.d(TAG, "【站点信息】... 还有 ${siteEntities.size - 5} 个站点")
                        }
                        
                        // 步骤3.3: 更新当前站点ID
                        tvBoxSourceDao.updateCurrentSiteId(tvBoxSourceId, defaultSiteId)
                        Log.d(TAG, "【数据库操作】已更新当前站点ID: $defaultSiteId")
                        
                        // 返回配置结果（videos为空，因为这是配置解析，不是视频解析）
                        ParseResult(
                            sourceUrl = fullUrl,
                            videos = emptyList(),
                            categories = emptyList(),
                            pageInfo = null,
                            isConfig = true
                        )
                    }
                    // 【分支2】视频内容解析结果
                    // 触发场景: 解析站点API URL时（如切换站点、刷新视频列表）
                    is ParsingResult.Content -> {
                        // 获取当前TvBoxSource和站点ID
                        val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
                        val tvBoxSourceId = currentTvBoxSource?.id ?: "default"
                        Log.d(TAG, "【内容解析】当前TvBoxSource: $tvBoxSourceId")
                        
                        // sourceId参数优先，否则使用当前TvBoxSource的currentSiteId
                        val siteId = sourceId ?: currentTvBoxSource?.currentSiteId ?: run {
                            Log.e(TAG, "【错误】无法确定站点ID，解析终止。sourceId参数: $sourceId, currentSiteId: ${currentTvBoxSource?.currentSiteId}")
                            return@withContext null
                        }
                        Log.d(TAG, "【内容解析】使用站点ID: $siteId")
                        
                        val parseResult = result.result.copy(sourceUrl = fullUrl)
                        Log.i(TAG, "【内容解析】成功解析 ${parseResult.videos.size} 个视频，${parseResult.categories.size} 个分类，站点ID: $siteId")
                        
                        // 显示前几个视频信息
                        parseResult.videos.take(3).forEach { video ->
                            Log.d(TAG, "【视频信息】标题: ${video.title}, 分类: ${video.category}, URL: ${video.url}")
                        }
                        if (parseResult.videos.size > 3) {
                            Log.d(TAG, "【视频信息】... 还有 ${parseResult.videos.size - 3} 个视频")
                        }
                        
                        // 步骤3: 保存视频到数据库
                        saveVideosToDatabase(parseResult, tvBoxSourceId, siteId)
                        
                        parseResult
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "【解析失败】URL: $url, 错误: ${e.message}", e)
                null
            }
        }
    }

    /**
     * 获取当前站点的视频列表
     * 
     * 【调用场景】
     * - VideoListViewModel.refresh() → loadCurrentSourceData() → fetchVideosForCurrentSource()
     * 
     * 【流程】
     * 1. 从数据库获取当前TvBoxSource和站点信息
     * 2. 构建站点API URL（支持分页）
     * 3. 调用 parseVideoList() 解析视频
     * 
     * 【注意】
     * - 如果当前没有TvBoxSource或站点，返回null
     * - 优先使用站点的api字段，如果没有则使用baseUrl
     */
    override suspend fun fetchVideosForCurrentSource(page: Int): ParseResult? {
        return withContext(Dispatchers.IO) {
            Log.d(TAG, "【获取当前站点视频】开始，页码: $page")
            
            // 步骤1: 获取当前TvBoxSource
            val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync() ?: run {
                Log.w(TAG, "【警告】当前没有TvBoxSource，无法获取视频")
                return@withContext null
            }
            Log.d(TAG, "【获取当前站点视频】TvBoxSource ID: ${currentTvBoxSource.id}")
            
            // 步骤2: 获取当前站点ID
            val currentSiteId = currentTvBoxSource.currentSiteId ?: run {
                Log.w(TAG, "【警告】当前TvBoxSource没有设置站点ID，无法获取视频")
                return@withContext null
            }
            Log.d(TAG, "【获取当前站点视频】站点ID: $currentSiteId")
            
            // 步骤3: 从数据库获取站点信息
            val site = siteDao.getSiteById(currentSiteId) ?: run {
                Log.w(TAG, "【警告】找不到站点: $currentSiteId")
                return@withContext null
            }
            Log.d(TAG, "【获取当前站点视频】站点名称: ${site.name}, api字段: ${site.api}, baseUrl: ${site.baseUrl}")
            
            // 步骤4: 构建请求URL（优先使用api字段）
            val baseUrl = site.api ?: site.baseUrl
            val requestUrl = if (page > 1) {
                // 分页参数：如果URL已有参数则用&，否则用?
                if (baseUrl.contains("?")) "$baseUrl&pg=$page" else "$baseUrl?pg=$page"
            } else baseUrl
            
            Log.i(TAG, "【获取当前站点视频】站点: ${site.name}, 请求URL: $requestUrl, 页码: $page")
            
            // 步骤5: 调用解析方法
            parseVideoList(requestUrl, page, currentSiteId)
        }
    }

    /**
     * 构建完整URL（添加分页参数）
     * 
     * 【参数格式】
     * - page=1: 返回原URL
     * - page>1: 添加?page=N 或 &page=N
     */
    private fun buildFullUrl(url: String, page: Int): String {
        return if (page > 1) {
            if (url.contains("?")) "$url&page=$page" else "$url?page=$page"
        } else url
    }

    /**
     * 保存视频列表到数据库
     * 
     * 【数据流向】
     * ParseResult.videos → VideoEntity → 数据库videos表
     * 
     * 【保存策略】
     * 1. 先删除该站点下的所有旧视频（避免重复）
     * 2. 插入新解析的视频列表
     * 
     * 【注意】
     * - 视频ID格式: "$tvBoxSourceId:$siteId:$videoId"（确保唯一性）
     * - 如果视频数量很大，可能需要分批插入
     */
    private suspend fun saveVideosToDatabase(result: ParseResult, tvBoxSourceId: String, siteId: String) {
        Log.i(TAG, "【数据库保存】开始保存 ${result.videos.size} 个视频，TvBoxSource: $tvBoxSourceId, 站点: $siteId")
        
        // 步骤1: 删除该站点下的所有旧视频（避免数据重复）
        Log.d(TAG, "【数据库清理】开始删除旧视频")
        videoDao.deleteVideosBySite(tvBoxSourceId, siteId)
        Log.d(TAG, "【数据库清理】已删除旧视频")
        
        // 步骤2: 转换Domain模型为Entity并批量插入
        Log.d(TAG, "【数据库保存】开始转换并插入视频实体")
        val videoEntities = result.videos.map { it.toEntity(tvBoxSourceId, siteId) }
        videoDao.insertVideos(videoEntities)
        Log.i(TAG, "【数据库保存】完成，已保存 ${videoEntities.size} 个视频到数据库")
        
        // 显示前几个视频的ID用于调试
        videoEntities.take(3).forEach { entity ->
            Log.d(TAG, "【视频实体】ID: ${entity.id}, 标题: ${entity.title}")
        }
    }

    /**
     * 解析视频详情页
     * 
     * 【调用场景】
     * - VideoDetailFragment → VideoDetailViewModel → parseVideoDetail()
     * 
     * 【流程】
     * 1. 网络请求获取详情页HTML
     * 2. 使用HtmlParser解析视频信息（标题、播放URL、描述等）
     * 3. 保存到数据库（如果当前有TvBoxSource和站点）
     * 
     * 【注意】
     * - 使用HTML解析策略，不支持JSON格式的详情页
     * - 如果当前没有TvBoxSource，视频不会保存到数据库
     */
    override suspend fun parseVideoDetail(videoUrl: String): Video? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "【解析详情】开始解析视频详情: $videoUrl")
                
                // 步骤1: 网络请求
                val html = videoApiService.getPage(videoUrl)
                
                // 步骤2: HTML解析
                val video = htmlParser.parseVideoDetail(html, videoUrl)
                
                // 步骤3: 保存到数据库（可选）
                val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
                val tvBoxSourceId = currentTvBoxSource?.id
                val siteId = currentTvBoxSource?.currentSiteId
                if (!tvBoxSourceId.isNullOrBlank() && !siteId.isNullOrBlank()) {
                    videoDao.insertVideo(video.toEntity(tvBoxSourceId, siteId))
                    Log.d(TAG, "【数据库保存】视频详情已保存: ${video.title}")
                } else {
                    Log.w(TAG, "【警告】当前没有TvBoxSource，视频详情未保存到数据库")
                }
                
                Log.d(TAG, "【解析详情】成功: ${video.title}")
                video
            } catch (e: Exception) {
                Log.e(TAG, "【解析详情】失败: $videoUrl", e)
                null
            }
        }
    }

    /**
     * 搜索视频
     * 
     * 【调用场景】
     * - VideoListViewModel.searchVideos() → searchVideos()
     * 
     * 【流程】
     * 1. 构建搜索URL（使用默认搜索URL + 关键词）
     * 2. 网络请求获取搜索结果HTML
     * 3. 使用HtmlParser解析搜索结果
     * 
     * 【注意】
     * - 使用固定的 DEFAULT_SEARCH_URL，可能不适用于所有站点
     * - 关键词会进行URL编码
     */
    override suspend fun searchVideos(keyword: String, page: Int): ParseResult? {
        return withContext(Dispatchers.IO) {
            try {
                // 步骤1: URL编码关键词
                val encodedKeyword = java.net.URLEncoder.encode(keyword, UTF_8_ENCODING)
                val searchUrl = "$DEFAULT_SEARCH_URL?wd=$encodedKeyword&page=$page"
                Log.d(TAG, "【搜索】关键词: $keyword, URL: $searchUrl")
                
                // 步骤2: 网络请求
                val html = videoApiService.getPage(searchUrl)
                
                // 步骤3: HTML解析搜索结果
                htmlParser.parseSearchResults(html, searchUrl, keyword)
            } catch (e: Exception) {
                Log.e(TAG, "【搜索】失败: $keyword", e)
                null
            }
        }
    }

    /**
     * 获取当前站点的所有视频（Flow）
     * 
     * 【调用场景】
     * - VideoListViewModel.loadVideosFromDatabase() → getAllVideos()
     * 
     * 【数据流向】
     * 数据库videos表 → VideoEntity → Video (Domain模型) → UI
     * 
     * 【响应式更新】
     * - 当TvBoxSource变化时，自动切换数据源
     * - 当数据库videos表变化时，自动更新UI
     * 
     * 【注意】
     * - 只返回当前TvBoxSource和当前站点的视频
     * - 如果没有当前TvBoxSource或站点，返回空列表
     */
    override fun getAllVideos(): Flow<List<Video>> =
        tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            val siteId = tvBoxSource?.currentSiteId
            if (tvBoxSource == null || siteId.isNullOrBlank()) {
                Log.w(TAG, "【获取视频】当前没有TvBoxSource或站点，返回空列表")
                return@flatMapLatest flowOf(emptyList())
            }
            Log.d(TAG, "【获取视频】TvBoxSource: ${tvBoxSource.id}, 站点: $siteId")
            videoDao.getVideosBySite(tvBoxSource.id, siteId).map { it.toDomainList() }
        }

    /**
     * 按分类获取视频（Flow）
     * 
     * 【调用场景】
     * - VideoListViewModel.selectCategory() → getVideosByCategory()
     * 
     * 【数据流向】
     * 数据库videos表（按category过滤） → VideoEntity → Video → UI
     * 
     * 【注意】
     * - 只返回当前TvBoxSource和当前站点的视频
     * - 分类名称必须完全匹配
     */
    override fun getVideosByCategory(category: String): Flow<List<Video>> =
        tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            val siteId = tvBoxSource?.currentSiteId
            if (tvBoxSource == null || siteId.isNullOrBlank()) {
                Log.w(TAG, "【获取分类视频】当前没有TvBoxSource或站点，返回空列表")
                return@flatMapLatest flowOf(emptyList())
            }
            Log.d(TAG, "【获取分类视频】分类: $category, TvBoxSource: ${tvBoxSource.id}, 站点: $siteId")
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

    /**
     * 获取当前站点的所有分类（Flow）
     * 
     * 【调用场景】
     * - VideoListViewModel.loadCategories() → getAllCategories()
     * 
     * 【数据来源】
     * - 从数据库videos表的category字段去重获取
     * - 不是从站点配置的categories字段获取
     * 
     * 【响应式更新】
     * - 当TvBoxSource变化时，自动切换数据源
     * - 当数据库videos表的category变化时，自动更新UI
     * 
     * 【注意】
     * - 只返回当前TvBoxSource和当前站点的分类
     * - 分类名称来自已解析视频的category字段
     */
    override fun getAllCategories(): Flow<List<VideoCategory>> {
        return tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            val siteId = tvBoxSource?.currentSiteId
            if (tvBoxSource == null || siteId.isNullOrBlank()) {
                Log.w(TAG, "【获取分类】当前没有TvBoxSource或站点，返回空列表")
                return@flatMapLatest flowOf(emptyList())
            }
            Log.d(TAG, "【获取分类】TvBoxSource: ${tvBoxSource.id}, 站点: $siteId")
            // 从数据库videos表获取去重后的分类名称
            videoDao.getAllCategories(tvBoxSource.id, siteId).map { categories ->
                categories.map { name -> VideoCategory(id = name, name = name, url = "", description = null) }
            }
        }
    }
}
