package com.nedhuo.customtv.data.remote.parser.impl

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.nedhuo.customtv.data.remote.ParseException
import com.nedhuo.customtv.data.remote.model.CmsResponseDto
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.data.remote.parser.base.ParsingStrategy
import com.nedhuo.customtv.data.remote.spider.SpiderApiClient
import com.nedhuo.customtv.data.remote.spider.SpiderResponse
import com.nedhuo.customtv.domain.model.PageInfo
import com.nedhuo.customtv.domain.model.ParseResult
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoCategory
import com.nedhuo.customtv.domain.model.VideoSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spider 类型站点解析策略
 *
 * 【适用场景】
 * 解析 Spider 类型站点（type=3），包括：
 * 1. drpy/drpy2 类型站点
 * 2. csp_ 前缀的 API
 * 3. 需要 jar 包支持的站点
 *
 * 【工作原理】
 * Spider 类型站点通常有 baseUrl 指向一个 PHP 代理服务，
 * 该服务接收标准 CMS API 参数并返回 JSON 数据。
 *
 * 【支持的响应格式】
 * 1. 标准 CMS JSON 格式（包含 list、class 字段）
 * 2. drpy 格式（包含 homeVod、homeClass 等字段）
 * 3. 简化 JSON 格式（直接返回数组）
 */
@Singleton
class SpiderParsingStrategy @Inject constructor(
    private val spiderApiClient: SpiderApiClient
) : ParsingStrategy {

    companion object {
        private const val TAG = "SpiderParser"
    }

    private val gson = Gson()

    /**
     * Spider 解析上下文，用于传递站点配置
     */
    private var currentSource: VideoSource? = null

    /**
     * 设置当前解析的站点配置
     */
    fun setCurrentSource(source: VideoSource) {
        currentSource = source
    }

    /**
     * 检测内容是否为 Spider 类型
     *
     * 【注意】
     * Spider 类型的检测比较特殊：
     * 1. 如果 URL 以 csp_ 开头，则认为是 Spider 类型
     * 2. 如果内容包含 drpy 特征字段，则认为是 Spider 类型
     * 3. 通常 Spider 类型不会直接传递内容，而是需要主动请求
     */
    override fun isSupported(content: String, url: String): Boolean {
        // 检查 URL 是否为 csp_ 格式
        if (url.startsWith("csp_")) {
            Log.d(TAG, "【Spider检测】URL 为 csp_ 格式，匹配 Spider 类型")
            return true
        }

        // 检查 URL 是否包含 drpy 关键字
        if (url.contains("drpy") || url.contains("meow.php")) {
            Log.d(TAG, "【Spider检测】URL 包含 drpy/meow 关键字，匹配 Spider 类型")
            return true
        }

        // 检查内容是否为 drpy 格式
        val trimmed = content.trim()
        if (trimmed.startsWith("{")) {
            try {
                val json = gson.fromJson(trimmed, JsonObject::class.java)
                // drpy 格式特征字段
                if (json.has("homeVod") || json.has("homeClass") || json.has("jx")) {
                    Log.d(TAG, "【Spider检测】内容包含 drpy 特征字段，匹配 Spider 类型")
                    return true
                }
            } catch (e: Exception) {
                // 忽略解析错误
            }
        }

        return false
    }

    /**
     * 解析 Spider 类型站点内容
     */
    override suspend fun parse(content: String, url: String): ParsingResult {
        Log.d(TAG, "【Spider解析】开始解析")
        Log.d(TAG, "  URL: $url")
        Log.d(TAG, "  内容长度: ${content.length}")

        try {
            // 如果有当前站点配置，尝试使用 Spider API 客户端请求数据
            val source = currentSource
            if (source != null && content.isEmpty()) {
                Log.d(TAG, "【Spider解析】使用 SpiderApiClient 请求数据")
                return parseWithApiClient(source)
            }

            // 直接解析传入的内容
            return parseContent(content, url)
        } catch (e: ParseException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "【Spider解析失败】", e)
            throw ParseException("Spider解析失败: ${e.message}", e)
        }
    }

    /**
     * 使用 Spider API 客户端请求并解析数据
     */
    private suspend fun parseWithApiClient(source: VideoSource): ParsingResult {
        Log.d(TAG, "【Spider API】请求站点: ${source.name}")

        // 首先尝试请求首页数据
        val homeResponse = spiderApiClient.requestHome(source)

        return when (homeResponse) {
            is SpiderResponse.Success -> {
                Log.d(TAG, "【Spider API】首页请求成功")
                parseContent(homeResponse.content, source.baseUrl)
            }
            is SpiderResponse.Error -> {
                Log.w(TAG, "【Spider API】首页请求失败: ${homeResponse.message}")
                // 尝试直接请求 baseUrl
                val directResponse = spiderApiClient.requestUrl(source.baseUrl)
                when (directResponse) {
                    is SpiderResponse.Success -> {
                        Log.d(TAG, "【Spider API】直接请求成功")
                        parseContent(directResponse.content, source.baseUrl)
                    }
                    is SpiderResponse.Error -> {
                        throw ParseException("Spider站点请求失败: ${directResponse.message}")
                    }
                }
            }
        }
    }

    /**
     * 解析 Spider 响应内容
     */
    private fun parseContent(content: String, url: String): ParsingResult {
        val trimmed = content.trim()
        Log.d(TAG, "【Spider内容解析】")
        Log.d(TAG, "  内容预览: ${trimmed.take(300)}")

        // 检测内容格式并选择解析方式
        return when {
            // 标准 CMS JSON 格式
            isCmsFormat(trimmed) -> {
                Log.d(TAG, "【Spider内容解析】检测到 CMS JSON 格式")
                parseCmsFormat(trimmed, url)
            }
            // drpy 格式
            isDrpyFormat(trimmed) -> {
                Log.d(TAG, "【Spider内容解析】检测到 drpy 格式")
                parseDrpyFormat(trimmed, url)
            }
            // JSON 数组格式
            trimmed.startsWith("[") -> {
                Log.d(TAG, "【Spider内容解析】检测到 JSON 数组格式")
                parseArrayFormat(trimmed, url)
            }
            // 其他 JSON 对象格式
            trimmed.startsWith("{") -> {
                Log.d(TAG, "【Spider内容解析】检测到其他 JSON 对象格式")
                parseGenericJsonFormat(trimmed, url)
            }
            else -> {
                throw ParseException("Spider响应格式不支持: ${trimmed.take(100)}")
            }
        }
    }

    /**
     * 检测是否为 CMS 格式
     */
    private fun isCmsFormat(content: String): Boolean {
        return content.contains("\"list\"") &&
            (content.contains("\"class\"") || content.contains("\"code\""))
    }

    /**
     * 检测是否为 drpy 格式
     */
    private fun isDrpyFormat(content: String): Boolean {
        return content.contains("\"homeVod\"") ||
            content.contains("\"homeClass\"") ||
            content.contains("\"vod_list\"")
    }

    /**
     * 解析 CMS 格式
     */
    private fun parseCmsFormat(content: String, url: String): ParsingResult {
        Log.d(TAG, "【CMS格式解析】开始")

        try {
            val response = gson.fromJson(content, CmsResponseDto::class.java)

            // 转换分类
            val categories = response.categories.mapIndexed { index, dto ->
                VideoCategory(
                    id = dto.typeId,
                    name = dto.typeName,
                    url = url,
                    description = null,
                    parentId = dto.typePid,
                    sortOrder = dto.typeSort ?: index
                )
            }

            // 转换视频
            val videos = response.videos.map { dto ->
                Video(
                    id = dto.vodId,
                    title = dto.vodName,
                    url = url,
                    thumbnailUrl = dto.vodPic,
                    duration = null,
                    description = dto.getDescription(),
                    category = dto.typeName ?: categories.find { it.id == dto.typeId }?.name,
                    playUrl = dto.vodPlayUrl,
                    playFrom = dto.vodPlayFrom,
                    sourceUrl = url,
                    remarks = dto.vodRemarks,
                    year = dto.vodYear,
                    area = dto.vodArea,
                    actor = dto.vodActor,
                    director = dto.vodDirector,
                    score = dto.vodScore ?: dto.vodDoubanScore
                )
            }

            // 构建分页信息
            val currentPage = response.page?.toIntOrNull() ?: 1
            val pageInfo = PageInfo(
                currentPage = currentPage,
                totalPages = response.pageCount,
                totalItems = response.total,
                hasNextPage = currentPage < response.pageCount,
                hasPreviousPage = currentPage > 1
            )

            Log.i(TAG, "【CMS格式解析完成】视频: ${videos.size}, 分类: ${categories.size}")

            return ParsingResult.Content(
                ParseResult(
                    sourceUrl = url,
                    videos = videos,
                    categories = categories,
                    pageInfo = pageInfo,
                    isConfig = false
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "【CMS格式解析失败】", e)
            throw ParseException("CMS格式解析失败: ${e.message}", e)
        }
    }

    /**
     * 解析 drpy 格式
     */
    private fun parseDrpyFormat(content: String, url: String): ParsingResult {
        Log.d(TAG, "【drpy格式解析】开始")

        try {
            val json = gson.fromJson(content, JsonObject::class.java)

            // 解析分类
            val categories = mutableListOf<VideoCategory>()
            val homeClass = json.getAsJsonArray("homeClass")
                ?: json.getAsJsonArray("class")
            homeClass?.forEach { element ->
                val obj = element.asJsonObject
                categories.add(
                    VideoCategory(
                        id = obj.get("type_id")?.asString
                            ?: obj.get("tid")?.asString ?: "",
                        name = obj.get("type_name")?.asString
                            ?: obj.get("tname")?.asString ?: "",
                        url = url,
                        description = null,
                        parentId = null,
                        sortOrder = categories.size
                    )
                )
            }

            // 解析视频
            val videos = mutableListOf<Video>()
            val homeVod = json.getAsJsonArray("homeVod")
                ?: json.getAsJsonArray("vod_list")
                ?: json.getAsJsonArray("list")
            homeVod?.forEach { element ->
                val obj = element.asJsonObject
                videos.add(parseVideoFromJson(obj, url, categories))
            }

            Log.i(TAG, "【drpy格式解析完成】视频: ${videos.size}, 分类: ${categories.size}")

            return ParsingResult.Content(
                ParseResult(
                    sourceUrl = url,
                    videos = videos,
                    categories = categories,
                    pageInfo = PageInfo(1, 1, videos.size, false, false),
                    isConfig = false
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "【drpy格式解析失败】", e)
            throw ParseException("drpy格式解析失败: ${e.message}", e)
        }
    }

    /**
     * 解析 JSON 数组格式
     */
    private fun parseArrayFormat(content: String, url: String): ParsingResult {
        Log.d(TAG, "【数组格式解析】开始")

        try {
            val array = gson.fromJson(content, JsonArray::class.java)
            val videos = mutableListOf<Video>()

            array.forEach { element ->
                if (element.isJsonObject) {
                    videos.add(parseVideoFromJson(element.asJsonObject, url, emptyList()))
                }
            }

            Log.i(TAG, "【数组格式解析完成】视频: ${videos.size}")

            return ParsingResult.Content(
                ParseResult(
                    sourceUrl = url,
                    videos = videos,
                    categories = emptyList(),
                    pageInfo = PageInfo(1, 1, videos.size, false, false),
                    isConfig = false
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "【数组格式解析失败】", e)
            throw ParseException("数组格式解析失败: ${e.message}", e)
        }
    }

    /**
     * 解析通用 JSON 对象格式
     */
    private fun parseGenericJsonFormat(content: String, url: String): ParsingResult {
        Log.d(TAG, "【通用JSON格式解析】开始")

        try {
            val json = gson.fromJson(content, JsonObject::class.java)
            val videos = mutableListOf<Video>()
            val categories = mutableListOf<VideoCategory>()

            // 尝试找到视频列表
            val videoKeys = listOf("list", "data", "videos", "vod_list", "items", "result")
            for (key in videoKeys) {
                if (json.has(key) && json.get(key).isJsonArray) {
                    json.getAsJsonArray(key).forEach { element ->
                        if (element.isJsonObject) {
                            videos.add(parseVideoFromJson(element.asJsonObject, url, categories))
                        }
                    }
                    if (videos.isNotEmpty()) {
                        Log.d(TAG, "【通用JSON格式解析】从 '$key' 字段找到 ${videos.size} 个视频")
                        break
                    }
                }
            }

            // 尝试找到分类列表
            val categoryKeys = listOf("class", "categories", "types", "homeClass")
            for (key in categoryKeys) {
                if (json.has(key) && json.get(key).isJsonArray) {
                    json.getAsJsonArray(key).forEachIndexed { index, element ->
                        if (element.isJsonObject) {
                            val obj = element.asJsonObject
                            categories.add(
                                VideoCategory(
                                    id = obj.get("type_id")?.asString
                                        ?: obj.get("id")?.asString
                                        ?: index.toString(),
                                    name = obj.get("type_name")?.asString
                                        ?: obj.get("name")?.asString ?: "未知分类",
                                    url = url,
                                    description = null,
                                    parentId = null,
                                    sortOrder = index
                                )
                            )
                        }
                    }
                    if (categories.isNotEmpty()) {
                        Log.d(TAG, "【通用JSON格式解析】从 '$key' 字段找到 ${categories.size} 个分类")
                        break
                    }
                }
            }

            // 解析分页信息
            val currentPage = json.get("page")?.asString?.toIntOrNull()
                ?: json.get("pg")?.asInt ?: 1
            val totalPages = json.get("pagecount")?.asInt
                ?: json.get("total_page")?.asInt ?: 1
            val totalItems = json.get("total")?.asInt
                ?: json.get("count")?.asInt ?: videos.size

            Log.i(TAG, "【通用JSON格式解析完成】视频: ${videos.size}, 分类: ${categories.size}")

            return ParsingResult.Content(
                ParseResult(
                    sourceUrl = url,
                    videos = videos,
                    categories = categories,
                    pageInfo = PageInfo(
                        currentPage = currentPage,
                        totalPages = totalPages,
                        totalItems = totalItems,
                        hasNextPage = currentPage < totalPages,
                        hasPreviousPage = currentPage > 1
                    ),
                    isConfig = false
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "【通用JSON格式解析失败】", e)
            throw ParseException("通用JSON格式解析失败: ${e.message}", e)
        }
    }

    /**
     * 从 JSON 对象解析视频
     */
    private fun parseVideoFromJson(
        json: JsonObject,
        url: String,
        categories: List<VideoCategory>
    ): Video {
        val id = json.get("vod_id")?.asString
            ?: json.get("id")?.asString
            ?: json.get("vid")?.asString
            ?: ""

        val title = json.get("vod_name")?.asString
            ?: json.get("title")?.asString
            ?: json.get("name")?.asString
            ?: "未知标题"

        val pic = json.get("vod_pic")?.asString
            ?: json.get("pic")?.asString
            ?: json.get("thumb")?.asString
            ?: json.get("cover")?.asString

        val typeId = json.get("type_id")?.asString
            ?: json.get("tid")?.asString

        val typeName = json.get("type_name")?.asString
            ?: json.get("category")?.asString
            ?: categories.find { it.id == typeId }?.name

        return Video(
            id = id,
            title = title,
            url = url,
            thumbnailUrl = pic,
            duration = null,
            description = json.get("vod_content")?.asString
                ?: json.get("vod_blurb")?.asString
                ?: json.get("desc")?.asString,
            category = typeName,
            playUrl = json.get("vod_play_url")?.asString
                ?: json.get("play_url")?.asString,
            playFrom = json.get("vod_play_from")?.asString
                ?: json.get("play_from")?.asString,
            sourceUrl = url,
            remarks = json.get("vod_remarks")?.asString
                ?: json.get("note")?.asString
                ?: json.get("remarks")?.asString,
            year = json.get("vod_year")?.asString
                ?: json.get("year")?.asString,
            area = json.get("vod_area")?.asString
                ?: json.get("area")?.asString,
            actor = json.get("vod_actor")?.asString
                ?: json.get("actor")?.asString,
            director = json.get("vod_director")?.asString
                ?: json.get("director")?.asString,
            score = json.get("vod_score")?.asString
                ?: json.get("score")?.asString
                ?: json.get("vod_douban_score")?.asString
        )
    }
}
