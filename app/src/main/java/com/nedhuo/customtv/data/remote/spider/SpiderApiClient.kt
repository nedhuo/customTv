package com.nedhuo.customtv.data.remote.spider

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.nedhuo.customtv.data.remote.model.CmsResponseDto
import com.nedhuo.customtv.domain.model.VideoSource
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Spider API 客户端
 *
 * 【功能概述】
 * 处理 Spider 类型站点（type=3）的 HTTP 请求
 * Spider 类型站点通常有两种形式：
 * 1. drpy 类型：api 指向 JavaScript 文件，需要 JS 引擎执行
 * 2. PHP 代理类型：baseUrl 指向 PHP 服务，可以直接请求
 *
 * 【支持的 API 格式】
 * - 首页数据: {baseUrl} 或 {baseUrl}&ac=home
 * - 分类数据: {baseUrl}&ac=class
 * - 视频列表: {baseUrl}&ac=videolist&t={分类ID}&pg={页码}
 * - 视频详情: {baseUrl}&ac=detail&ids={视频ID}
 * - 搜索: {baseUrl}&ac=videolist&wd={关键词}&pg={页码}
 */
@Singleton
class SpiderApiClient @Inject constructor() {

    companion object {
        private const val TAG = "SpiderApiClient"
        private const val CONNECT_TIMEOUT = 30L
        private const val READ_TIMEOUT = 30L
        private const val WRITE_TIMEOUT = 30L
    }

    private val gson = Gson()

    /**
     * 配置的 OkHttpClient，带有合理的超时设置
     */
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /**
     * 请求 Spider 站点首页数据
     *
     * @param source 视频源配置
     * @return 响应内容字符串
     */
    suspend fun requestHome(source: VideoSource): SpiderResponse {
        val url = buildHomeUrl(source)
        return executeRequest(url, "首页")
    }

    /**
     * 请求分类列表
     *
     * @param source 视频源配置
     * @return 响应内容字符串
     */
    suspend fun requestCategories(source: VideoSource): SpiderResponse {
        val url = buildCategoryUrl(source)
        return executeRequest(url, "分类")
    }

    /**
     * 请求视频列表
     *
     * @param source 视频源配置
     * @param categoryId 分类ID
     * @param page 页码
     * @return 响应内容字符串
     */
    suspend fun requestVideoList(
        source: VideoSource,
        categoryId: String? = null,
        page: Int = 1
    ): SpiderResponse {
        val url = buildVideoListUrl(source, categoryId, page)
        return executeRequest(url, "视频列表")
    }

    /**
     * 请求视频详情
     *
     * @param source 视频源配置
     * @param videoId 视频ID
     * @return 响应内容字符串
     */
    suspend fun requestDetail(source: VideoSource, videoId: String): SpiderResponse {
        val url = buildDetailUrl(source, videoId)
        return executeRequest(url, "视频详情")
    }

    /**
     * 请求搜索
     *
     * @param source 视频源配置
     * @param keyword 搜索关键词
     * @param page 页码
     * @return 响应内容字符串
     */
    suspend fun requestSearch(
        source: VideoSource,
        keyword: String,
        page: Int = 1
    ): SpiderResponse {
        val url = buildSearchUrl(source, keyword, page)
        return executeRequest(url, "搜索")
    }

    /**
     * 直接请求指定 URL
     *
     * @param url 请求 URL
     * @return 响应内容字符串
     */
    suspend fun requestUrl(url: String): SpiderResponse {
        return executeRequest(url, "直接请求")
    }

    /**
     * 构建首页 URL
     */
    private fun buildHomeUrl(source: VideoSource): String {
        val baseUrl = getEffectiveUrl(source)
        return appendParam(baseUrl, "ac", "home")
    }

    /**
     * 构建分类 URL
     */
    private fun buildCategoryUrl(source: VideoSource): String {
        val baseUrl = getEffectiveUrl(source)
        return appendParam(baseUrl, "ac", "class")
    }

    /**
     * 构建视频列表 URL
     */
    private fun buildVideoListUrl(source: VideoSource, categoryId: String?, page: Int): String {
        var url = getEffectiveUrl(source)
        url = appendParam(url, "ac", "videolist")
        if (!categoryId.isNullOrBlank()) {
            url = appendParam(url, "t", categoryId)
        }
        url = appendParam(url, "pg", page.toString())
        return url
    }

    /**
     * 构建详情 URL
     */
    private fun buildDetailUrl(source: VideoSource, videoId: String): String {
        var url = getEffectiveUrl(source)
        url = appendParam(url, "ac", "detail")
        url = appendParam(url, "ids", videoId)
        return url
    }

    /**
     * 构建搜索 URL
     */
    private fun buildSearchUrl(source: VideoSource, keyword: String, page: Int): String {
        var url = getEffectiveUrl(source)
        url = appendParam(url, "ac", "videolist")
        url = appendParam(url, "wd", java.net.URLEncoder.encode(keyword, "UTF-8"))
        url = appendParam(url, "pg", page.toString())
        return url
    }

    /**
     * 获取有效的请求 URL
     * 优先使用 baseUrl，其次使用 api
     */
    private fun getEffectiveUrl(source: VideoSource): String {
        // Spider 类型站点：优先使用 baseUrl（PHP 代理地址）
        return source.baseUrl.takeIf { it.isNotBlank() && it.startsWith("http") }
            ?: source.api?.takeIf { it.startsWith("http") }
            ?: throw IllegalArgumentException("Spider站点缺少有效的URL: name=${source.name}, id=${source.id}")
    }

    /**
     * 附加 URL 参数
     */
    private fun appendParam(url: String, key: String, value: String): String {
        val separator = if (url.contains("?")) "&" else "?"
        return "$url$separator$key=$value"
    }

    /**
     * 执行 HTTP 请求
     */
    private suspend fun executeRequest(url: String, operation: String): SpiderResponse {
        return withContext(Dispatchers.IO) {
            Log.d(TAG, "【Spider请求】$operation")
            Log.d(TAG, "  URL: $url")

            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Accept", "application/json, text/plain, */*")
                    .build()

                val response = httpClient.newCall(request).execute()
                val code = response.code
                val body = response.body?.string() ?: ""

                Log.d(TAG, "【Spider响应】$operation")
                Log.d(TAG, "  状态码: $code")
                Log.d(TAG, "  响应长度: ${body.length}")

                if (body.isNotEmpty()) {
                    Log.d(TAG, "  响应预览: ${body.take(200)}")
                }

                if (response.isSuccessful && body.isNotEmpty()) {
                    SpiderResponse.Success(body, code)
                } else if (!response.isSuccessful) {
                    SpiderResponse.Error("HTTP请求失败: $code", code)
                } else {
                    SpiderResponse.Error("响应内容为空", code)
                }
            } catch (e: Exception) {
                Log.e(TAG, "【Spider请求失败】$operation", e)
                SpiderResponse.Error("请求异常: ${e.message}", -1)
            }
        }
    }

    /**
     * 检测 Spider 站点是否可用
     *
     * @param source 视频源配置
     * @return 是否可用及原因
     */
    suspend fun checkAvailability(source: VideoSource): Pair<Boolean, String> {
        return withContext(Dispatchers.IO) {
            try {
                val url = getEffectiveUrl(source)
                Log.d(TAG, "【检测Spider站点】${source.name}")
                Log.d(TAG, "  URL: $url")

                val response = requestUrl(url)
                when (response) {
                    is SpiderResponse.Success -> {
                        // 尝试解析响应，判断是否为有效的 JSON
                        val content = response.content
                        if (isValidSpiderResponse(content)) {
                            Pair(true, "站点可用")
                        } else {
                            Pair(false, "响应格式不符合预期: ${content.take(100)}")
                        }
                    }
                    is SpiderResponse.Error -> {
                        Pair(false, response.message)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "【检测Spider站点失败】${source.name}", e)
                Pair(false, "检测失败: ${e.message}")
            }
        }
    }

    /**
     * 检查响应是否为有效的 Spider 响应
     */
    private fun isValidSpiderResponse(content: String): Boolean {
        val trimmed = content.trim()
        // 检查是否为 JSON 格式
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return false
        }

        return try {
            // 尝试解析为 JSON
            gson.fromJson(trimmed, JsonObject::class.java)
            true
        } catch (e: Exception) {
            try {
                // 也可能是 JSON 数组
                gson.fromJson(trimmed, com.google.gson.JsonArray::class.java)
                true
            } catch (e2: Exception) {
                false
            }
        }
    }
}

/**
 * Spider API 响应封装
 */
sealed class SpiderResponse {
    /**
     * 成功响应
     */
    data class Success(
        val content: String,
        val httpCode: Int
    ) : SpiderResponse()

    /**
     * 错误响应
     */
    data class Error(
        val message: String,
        val httpCode: Int
    ) : SpiderResponse()
}
