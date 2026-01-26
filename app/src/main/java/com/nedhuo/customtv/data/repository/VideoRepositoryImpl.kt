package com.nedhuo.customtv.data.repository

import android.util.Log
import com.nedhuo.customtv.data.local.DatabaseHelper
import com.nedhuo.customtv.data.local.dao.SiteDao
import com.nedhuo.customtv.data.local.dao.TvBoxSourceDao
import com.nedhuo.customtv.data.local.dao.VideoDao
import com.nedhuo.customtv.data.local.entity.SiteEntity
import com.nedhuo.customtv.data.local.entity.TvBoxSourceEntity
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toDomain
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toDomainList
import com.nedhuo.customtv.data.local.mapper.VideoMapper.toEntity
import com.nedhuo.customtv.data.local.mapper.SiteMapper.toEntity
import com.nedhuo.customtv.data.remote.HtmlParser
import com.nedhuo.customtv.data.remote.VideoApiService
import com.nedhuo.customtv.data.remote.api.CmsApiHelper
import com.nedhuo.customtv.data.remote.parser.ParsingStrategyFactory
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.domain.constant.Constants.DEFAULT_SEARCH_URL
import com.nedhuo.customtv.domain.constant.Constants.UTF_8_ENCODING
import com.nedhuo.customtv.domain.model.ParseResult
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoCategory
import com.nedhuo.customtv.domain.repository.VideoRepository
import com.nedhuo.customtv.util.AppLogger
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
    private val databaseHelper: DatabaseHelper,
    private val videoDao: VideoDao,
    private val tvBoxSourceDao: TvBoxSourceDao,
    private val siteDao: SiteDao,
    private val htmlParser: HtmlParser,
    private val cmsApiHelper: CmsApiHelper
) : VideoRepository {

    companion object {
        private const val TAG = "VideoRepository"
        private const val COMPONENT = "VideoRepo"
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
            val fullUrl = buildFullUrl(url, page)
            val startTime = System.currentTimeMillis()

            try {
                AppLogger.logStart(AppLogger.MODULE_PARSE, "解析视频列表", COMPONENT)
                AppLogger.logDetail(AppLogger.MODULE_PARSE, "原始URL", url, COMPONENT)
                AppLogger.logDetail(AppLogger.MODULE_PARSE, "完整URL", fullUrl, COMPONENT)
                AppLogger.logDetail(AppLogger.MODULE_PARSE, "页码", page, COMPONENT)
                AppLogger.logDetail(AppLogger.MODULE_PARSE, "站点ID", sourceId ?: "未指定", COMPONENT)

                // 步骤1: 网络请求获取内容
                AppLogger.logStep(AppLogger.MODULE_NET, 1, "发起网络请求", COMPONENT)
                AppLogger.logNetworkRequest(fullUrl, COMPONENT)
                
                val content: String
                try {
                    content = videoApiService.getPage(fullUrl)
                    val duration = System.currentTimeMillis() - startTime
                    val contentType = AppLogger.detectContentType(content)
                    
                    AppLogger.logNetworkResponse(fullUrl, true, content.length, duration, component = COMPONENT)
                    AppLogger.logDetail(AppLogger.MODULE_NET, "内容类型", contentType, COMPONENT)

                    // 记录内容预览
                    AppLogger.logPreview(AppLogger.MODULE_NET, "响应内容预览", content, COMPONENT)
                } catch (e: Exception) {
                    val duration = System.currentTimeMillis() - startTime
                    AppLogger.logNetworkResponse(fullUrl, false, errorMsg = e.message, durationMs = duration, component = COMPONENT)
                    AppLogger.logError(AppLogger.MODULE_NET, "网络请求", e, mapOf("URL" to fullUrl), COMPONENT)
                    AppLogger.logEnd(AppLogger.MODULE_PARSE, "解析视频列表", false, COMPONENT)
                    return@withContext null
                }

                // 步骤2: 通过工厂模式自动选择合适的解析策略
                AppLogger.logStep(AppLogger.MODULE_PARSE, 2, "选择解析策略", COMPONENT)
                val result = parsingStrategyFactory.parse(content, fullUrl)

                when (result) {
                    is ParsingResult.Config -> {
                        AppLogger.i(AppLogger.MODULE_PARSE, "【配置解析成功】站点数: ${result.sources.size}", COMPONENT)
                        AppLogger.logDetail(AppLogger.MODULE_PARSE, "Spider", result.spider?.take(50) ?: "无", COMPONENT)

                        val tvBoxSourceId = url
                        val defaultSiteId = result.sources.firstOrNull()?.id
                        AppLogger.logDetail(AppLogger.MODULE_PARSE, "TvBoxSource ID", tvBoxSourceId, COMPONENT)
                        AppLogger.logDetail(AppLogger.MODULE_PARSE, "默认站点ID", defaultSiteId, COMPONENT)

                        // 输出前5个站点信息
                        result.sources.take(5).forEachIndexed { index, source ->
                            val typeDesc = AppLogger.getSiteTypeDescription(source.type)
                            AppLogger.d(AppLogger.MODULE_PARSE, "  站点${index + 1}: ${source.name} ($typeDesc)", COMPONENT)
                            AppLogger.d(AppLogger.MODULE_PARSE, "    API: ${source.api?.take(60) ?: "无"}", COMPONENT)
                        }
                        if (result.sources.size > 5) {
                            AppLogger.d(AppLogger.MODULE_PARSE, "  ... 还有 ${result.sources.size - 5} 个站点", COMPONENT)
                        }

                        // 统计站点类型
                        val typeStats = result.sources.groupBy { it.type }.mapValues { it.value.size }
                        AppLogger.i(AppLogger.MODULE_PARSE, "【站点类型统计】", COMPONENT)
                        typeStats.forEach { (type, count) ->
                            val typeDesc = AppLogger.getSiteTypeDescription(type)
                            AppLogger.d(AppLogger.MODULE_PARSE, "  $typeDesc: $count 个", COMPONENT)
                        }

                        // 保存数据
                        databaseHelper.saveTvBoxSource(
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
                        databaseHelper.setCurrentTvBoxSource(tvBoxSourceId)
                        databaseHelper.saveSites(result.sources, tvBoxSourceId)
                        databaseHelper.updateCurrentSiteId(tvBoxSourceId, defaultSiteId)

                        AppLogger.i(AppLogger.MODULE_DB, "配置源和 ${result.sources.size} 个站点已保存", COMPONENT)
                        AppLogger.logEnd(AppLogger.MODULE_PARSE, "解析视频列表", true, COMPONENT)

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

                        val siteId = sourceId ?: currentTvBoxSource?.currentSiteId ?: run {
                            AppLogger.e(AppLogger.MODULE_PARSE, "【错误】无法确定站点ID", COMPONENT)
                            AppLogger.logDetail(AppLogger.MODULE_PARSE, "sourceId参数", sourceId, COMPONENT)
                            AppLogger.logDetail(AppLogger.MODULE_PARSE, "currentSiteId", currentTvBoxSource?.currentSiteId, COMPONENT)
                            AppLogger.logEnd(AppLogger.MODULE_PARSE, "解析视频列表", false, COMPONENT)
                            return@withContext null
                        }

                        val parseResult = result.result.copy(sourceUrl = fullUrl)

                        AppLogger.i(AppLogger.MODULE_PARSE, "【内容解析成功】", COMPONENT)
                        AppLogger.logDetail(AppLogger.MODULE_PARSE, "视频数量", parseResult.videos.size, COMPONENT)
                        AppLogger.logDetail(AppLogger.MODULE_PARSE, "分类数量", parseResult.categories.size, COMPONENT)
                        AppLogger.logDetail(AppLogger.MODULE_PARSE, "站点ID", siteId, COMPONENT)

                        // 输出分类信息
                        if (parseResult.categories.isNotEmpty()) {
                            AppLogger.d(AppLogger.MODULE_PARSE, "分类列表: ${parseResult.categories.map { it.name }}", COMPONENT)
                        }

                        // 输出前3个视频信息
                        parseResult.videos.take(3).forEachIndexed { index, video ->
                            AppLogger.d(AppLogger.MODULE_PARSE, "  视频${index + 1}: ${video.title}", COMPONENT)
                        }
                        if (parseResult.videos.size > 3) {
                            AppLogger.d(AppLogger.MODULE_PARSE, "  ... 还有 ${parseResult.videos.size - 3} 个视频", COMPONENT)
                        }

                        // 保存数据
                        databaseHelper.saveVideos(parseResult.videos, tvBoxSourceId, siteId)
                        AppLogger.i(AppLogger.MODULE_DB, "${parseResult.videos.size} 个视频已保存", COMPONENT)
                        AppLogger.logEnd(AppLogger.MODULE_PARSE, "解析视频列表", true, COMPONENT)

                        parseResult
                    }
                }
            } catch (e: Exception) {
                AppLogger.logError(
                    AppLogger.MODULE_PARSE,
                    "解析视频列表",
                    e,
                    mapOf("URL" to fullUrl, "耗时" to "${System.currentTimeMillis() - startTime}ms"),
                    COMPONENT
                )
                AppLogger.logEnd(AppLogger.MODULE_PARSE, "解析视频列表", false, COMPONENT)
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
            val currentTvBoxSource = databaseHelper.getCurrentTvBoxSourceSync() ?: run {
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
            val site = databaseHelper.getSiteById(currentSiteId) ?: run {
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
     * 解析视频详情页
     *
     * 【调用场景】
     * - VideoDetailFragment → VideoDetailViewModel → parseVideoDetail()
     *
     * 【流程】
     * 1. 获取当前站点信息
     * 2. 根据站点类型选择解析方式：
     *    - JSON 站点（type=1）：使用 CMS API 详情接口
     *    - 其他站点：使用 HTML 解析
     * 3. 保存到数据库
     *
     * @param videoUrl 视频页面URL 或 视频ID
     */
    override suspend fun parseVideoDetail(videoUrl: String): Video? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "【解析详情】开始解析视频详情: $videoUrl")

                val currentTvBoxSource = databaseHelper.getCurrentTvBoxSourceSync()
                val siteId = currentTvBoxSource?.currentSiteId

                if (siteId != null) {
                    val site = databaseHelper.getSiteById(siteId)
                    if (site != null && cmsApiHelper.isJsonSite(site)) {
                        // JSON 站点使用 CMS API 获取详情
                        return@withContext fetchVideoDetailFromCmsApi(videoUrl, site, currentTvBoxSource)
                    }
                }

                // 非 JSON 站点使用 HTML 解析
                return@withContext parseVideoDetailFromHtml(videoUrl, currentTvBoxSource)
            } catch (e: Exception) {
                Log.e(TAG, "【解析详情】失败: $videoUrl", e)
                null
            }
        }
    }

    /**
     * 使用 CMS API 获取视频详情
     *
     * 【适用场景】
     * - JSON 类型站点（type=1）
     *
     * 【API 格式】
     * {api}?ac=detail&ids={videoId}
     */
    private suspend fun fetchVideoDetailFromCmsApi(
        videoId: String,
        site: SiteEntity,
        tvBoxSource: TvBoxSourceEntity?
    ): Video? {
        try {
            // 构建详情 API URL
            val detailUrl = cmsApiHelper.buildVideoDetailUrl(site, videoId)
            Log.d(TAG, "【CMS详情API】请求URL: $detailUrl")

            // 网络请求
            val content = videoApiService.getPage(detailUrl)

            // 使用解析策略工厂解析（会自动使用 CmsJsonParsingStrategy）
            val result = parsingStrategyFactory.parse(content, detailUrl)

            if (result is ParsingResult.Content) {
                val video = result.result.videos.firstOrNull()
                if (video != null) {
                    // 保存到数据库
                    saveVideoToDatabase(video, tvBoxSource)
                    Log.i(TAG, "【CMS详情API】解析成功: ${video.title}, 有播放URL: ${video.hasPlayUrl()}")
                    return video
                }
            }

            Log.w(TAG, "【CMS详情API】解析结果为空")
            return null
        } catch (e: Exception) {
            Log.e(TAG, "【CMS详情API】请求失败: ${e.message}", e)
            return null
        }
    }

    /**
     * 使用 HTML 解析视频详情
     *
     * 【适用场景】
     * - 非 JSON 类型站点
     * - CMS API 获取失败时的备用方案
     */
    private suspend fun parseVideoDetailFromHtml(
        videoUrl: String,
        tvBoxSource: TvBoxSourceEntity?
    ): Video? {
        try {
            val html = videoApiService.getPage(videoUrl)
            val video = htmlParser.parseVideoDetail(html, videoUrl)

            // 保存到数据库
            saveVideoToDatabase(video, tvBoxSource)

            Log.d(TAG, "【HTML详情解析】成功: ${video.title}")
            return video
        } catch (e: Exception) {
            Log.e(TAG, "【HTML详情解析】失败: $videoUrl", e)
            return null
        }
    }

    /**
     * 保存视频到数据库
     */
    private suspend fun saveVideoToDatabase(video: Video, tvBoxSource: TvBoxSourceEntity?) {
        val tvBoxSourceId = tvBoxSource?.id
        val siteId = tvBoxSource?.currentSiteId
        if (!tvBoxSourceId.isNullOrBlank() && !siteId.isNullOrBlank()) {
            val videoEntity = video.toEntity(tvBoxSourceId, siteId)
            videoDao.insertVideo(videoEntity)
            Log.d(TAG, "【数据库保存】视频已保存: ${video.title}")
        } else {
            Log.w(TAG, "【警告】当前没有TvBoxSource，视频未保存到数据库")
        }
    }

    /**
     * 搜索视频
     *
     * 【调用场景】
     * - VideoListViewModel.searchVideos() → searchVideos()
     *
     * 【流程】
     * 1. 获取当前站点信息
     * 2. 检查站点是否支持搜索
     * 3. 根据站点类型选择搜索方式：
     *    - JSON 站点：使用 CMS API 搜索接口
     *    - 其他站点：使用 HTML 解析
     * 4. 返回搜索结果
     *
     * @param keyword 搜索关键词
     * @param page 页码
     * @return 搜索结果，包含视频列表
     */
    override suspend fun searchVideos(keyword: String, page: Int): ParseResult? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "【搜索】关键词: $keyword, 页码: $page")

                val currentTvBoxSource = databaseHelper.getCurrentTvBoxSourceSync()
                val siteId = currentTvBoxSource?.currentSiteId

                if (siteId != null) {
                    val site = databaseHelper.getSiteById(siteId)
                    if (site != null) {
                        // 检查站点是否支持搜索
                        if (!cmsApiHelper.isSearchable(site)) {
                            Log.w(TAG, "【搜索】当前站点不支持搜索: ${site.name}")
                            return@withContext null
                        }

                        // JSON 站点使用 CMS API 搜索
                        if (cmsApiHelper.isJsonSite(site)) {
                            return@withContext searchFromCmsApi(keyword, page, site)
                        }
                    }
                }

                // 非 JSON 站点使用默认搜索URL
                return@withContext searchFromDefaultUrl(keyword, page)
            } catch (e: Exception) {
                Log.e(TAG, "【搜索】失败: $keyword", e)
                null
            }
        }
    }

    /**
     * 使用 CMS API 搜索视频
     *
     * 【API 格式】
     * {api}?ac=videolist&wd={关键词}&pg={页码}
     */
    private suspend fun searchFromCmsApi(
        keyword: String,
        page: Int,
        site: SiteEntity
    ): ParseResult? {
        try {
            // 构建搜索 URL
            val searchUrl = cmsApiHelper.buildSearchUrl(site, keyword, page)
            if (searchUrl == null) {
                Log.w(TAG, "【CMS搜索】站点不支持搜索: ${site.name}")
                return null
            }
            Log.d(TAG, "【CMS搜索】请求URL: $searchUrl")

            // 网络请求
            val content = videoApiService.getPage(searchUrl)

            // 使用解析策略工厂解析
            val result = parsingStrategyFactory.parse(content, searchUrl)

            return if (result is ParsingResult.Content) {
                Log.i(TAG, "【CMS搜索】成功，找到 ${result.result.videos.size} 个视频")
                result.result
            } else {
                Log.w(TAG, "【CMS搜索】结果不是内容类型")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "【CMS搜索】请求失败: ${e.message}", e)
            return null
        }
    }

    /**
     * 使用默认搜索URL搜索视频（HTML解析）
     *
     * 【适用场景】
     * - 非 JSON 类型站点
     * - 没有配置站点时
     */
    private suspend fun searchFromDefaultUrl(keyword: String, page: Int): ParseResult? {
        try {
            val encodedKeyword = java.net.URLEncoder.encode(keyword, UTF_8_ENCODING)
            val searchUrl = "$DEFAULT_SEARCH_URL?wd=$encodedKeyword&page=$page"
            Log.d(TAG, "【HTML搜索】请求URL: $searchUrl")

            val html = videoApiService.getPage(searchUrl)
            return htmlParser.parseSearchResults(html, searchUrl, keyword)
        } catch (e: Exception) {
            Log.e(TAG, "【HTML搜索】请求失败: ${e.message}", e)
            return null
        }
    }

    /**
     * 按分类获取视频列表
     *
     * 【调用场景】
     * - 选择分类后获取该分类下的视频
     *
     * 【流程】
     * 1. 获取当前站点信息
     * 2. 构建分类视频列表 URL
     * 3. 请求并解析数据
     *
     * @param categoryId 分类ID
     * @param page 页码
     * @return 解析结果
     */
    suspend fun fetchVideosByCategory(categoryId: String, page: Int = 1): ParseResult? {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "【分类视频】分类ID: $categoryId, 页码: $page")

                val currentTvBoxSource = databaseHelper.getCurrentTvBoxSourceSync()
                val siteId = currentTvBoxSource?.currentSiteId ?: return@withContext null
                val site = databaseHelper.getSiteById(siteId) ?: return@withContext null

                if (cmsApiHelper.isJsonSite(site)) {
                    // 构建分类视频列表 URL
                    val listUrl = cmsApiHelper.buildVideoListUrl(site, categoryId, page)
                    Log.d(TAG, "【分类视频】请求URL: $listUrl")

                    val content = videoApiService.getPage(listUrl)
                    val result = parsingStrategyFactory.parse(content, listUrl)

                    if (result is ParsingResult.Content) {
                        // 保存视频到数据库
                        val tvBoxSourceId = currentTvBoxSource.id
                        databaseHelper.saveVideos(result.result.videos, tvBoxSourceId, siteId)
                        Log.i(TAG, "【分类视频】成功，找到 ${result.result.videos.size} 个视频")
                        return@withContext result.result
                    }
                }

                null
            } catch (e: Exception) {
                Log.e(TAG, "【分类视频】请求失败: ${e.message}", e)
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
            databaseHelper.getVideoById(id)?.toDomain()
        }
    }

    override suspend fun saveVideo(video: Video) {
        withContext(Dispatchers.IO) {
            val currentTvBoxSource = databaseHelper.getCurrentTvBoxSourceSync()
            val tvBoxSourceId = currentTvBoxSource?.id
            val siteId = currentTvBoxSource?.currentSiteId
            if (!tvBoxSourceId.isNullOrBlank() && !siteId.isNullOrBlank()) {
                val videoEntity = video.toEntity(tvBoxSourceId, siteId)
                videoDao.insertVideo(videoEntity)
                Log.d(TAG, "【保存视频】已保存: ${video.title}")
            } else {
                Log.w(TAG, "【保存视频】当前没有TvBoxSource，视频未保存")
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
