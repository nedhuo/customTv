package com.nedhuo.customtv.data.remote.api

import com.nedhuo.customtv.data.local.entity.SiteEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * CMS API 辅助类
 *
 * 【功能概述】
 * 封装标准 CMS（苹果CMS、影视CMS等）的 API URL 构建逻辑
 *
 * 【支持的站点类型】
 * - type=0: XML 接口（待支持）
 * - type=1: JSON 接口（主要支持）
 * - type=3: Spider 爬虫接口（需要 jar 包支持，暂不支持）
 *
 * 【CMS JSON API 标准格式】
 * - 首页/分类列表: {api}?ac=videolist&t={分类ID}&pg={页码}
 * - 视频详情: {api}?ac=detail&ids={视频ID}
 * - 搜索视频: {api}?ac=videolist&wd={关键词}&pg={页码}
 *
 * 【参数说明】
 * - ac: 操作类型（videolist=列表, detail=详情）
 * - t: 分类ID（可选）
 * - pg: 页码（默认1）
 * - wd: 搜索关键词
 * - ids: 视频ID（详情接口支持多个，用逗号分隔）
 */
@Singleton
class CmsApiHelper @Inject constructor() {

    companion object {
        /**
         * 站点类型常量
         */
        const val SITE_TYPE_XML: Int = 0
        const val SITE_TYPE_JSON: Int = 1
        const val SITE_TYPE_SPIDER: Int = 3

        /**
         * API 操作类型
         */
        private const val ACTION_VIDEO_LIST: String = "videolist"
        private const val ACTION_DETAIL: String = "detail"

        /**
         * 参数名常量
         */
        private const val PARAM_ACTION: String = "ac"
        private const val PARAM_TYPE: String = "t"
        private const val PARAM_PAGE: String = "pg"
        private const val PARAM_KEYWORD: String = "wd"
        private const val PARAM_IDS: String = "ids"
    }

    /**
     * 构建视频列表 URL
     *
     * 【适用场景】
     * - 获取首页视频列表（不传 categoryId）
     * - 获取指定分类的视频列表（传 categoryId）
     *
     * 【生成的 URL 格式】
     * - {api}?ac=videolist&pg={page}
     * - {api}?ac=videolist&t={categoryId}&pg={page}
     *
     * @param site 站点实体
     * @param categoryId 分类ID（可选，null表示获取所有）
     * @param page 页码（默认1）
     * @return 完整的请求 URL
     */
    fun buildVideoListUrl(site: SiteEntity, categoryId: String? = null, page: Int = 1): String {
        val baseUrl = getBaseApiUrl(site)
        val params = mutableListOf<String>()

        // 添加操作类型参数
        params.add("$PARAM_ACTION=$ACTION_VIDEO_LIST")

        // 添加分类参数（如果有）
        if (!categoryId.isNullOrBlank()) {
            params.add("$PARAM_TYPE=$categoryId")
        }

        // 添加页码参数
        params.add("$PARAM_PAGE=$page")

        return appendParams(baseUrl, params)
    }

    /**
     * 构建视频详情 URL
     *
     * 【适用场景】
     * - 获取单个或多个视频的详细信息（包含播放URL）
     *
     * 【生成的 URL 格式】
     * - {api}?ac=detail&ids={videoId}
     * - {api}?ac=detail&ids={id1,id2,id3}（支持批量查询）
     *
     * @param site 站点实体
     * @param videoId 视频ID（支持逗号分隔的多个ID）
     * @return 完整的请求 URL
     */
    fun buildVideoDetailUrl(site: SiteEntity, videoId: String): String {
        val baseUrl = getBaseApiUrl(site)
        val params = listOf(
            "$PARAM_ACTION=$ACTION_DETAIL",
            "$PARAM_IDS=$videoId"
        )
        return appendParams(baseUrl, params)
    }

    /**
     * 构建批量视频详情 URL
     *
     * @param site 站点实体
     * @param videoIds 视频ID列表
     * @return 完整的请求 URL
     */
    fun buildBatchDetailUrl(site: SiteEntity, videoIds: List<String>): String {
        return buildVideoDetailUrl(site, videoIds.joinToString(","))
    }

    /**
     * 构建搜索 URL
     *
     * 【适用场景】
     * - 在站点内搜索视频
     *
     * 【生成的 URL 格式】
     * - {api}?ac=videolist&wd={keyword}&pg={page}
     *
     * 【注意事项】
     * - 搜索前应检查站点的 searchable 属性
     * - 关键词会自动进行 URL 编码
     *
     * @param site 站点实体
     * @param keyword 搜索关键词
     * @param page 页码（默认1）
     * @return 完整的请求 URL，如果站点不支持搜索则返回 null
     */
    fun buildSearchUrl(site: SiteEntity, keyword: String, page: Int = 1): String? {
        // 检查站点是否支持搜索
        if (site.searchable != 1 && site.quickSearch != 1) {
            return null
        }

        val baseUrl = getBaseApiUrl(site)
        val encodedKeyword = java.net.URLEncoder.encode(keyword, "UTF-8")
        val params = listOf(
            "$PARAM_ACTION=$ACTION_VIDEO_LIST",
            "$PARAM_KEYWORD=$encodedKeyword",
            "$PARAM_PAGE=$page"
        )
        return appendParams(baseUrl, params)
    }

    /**
     * 获取站点的基础 API URL
     *
     * 【优先级规则】
     * 1. 优先使用 api 字段（原始接口地址）
     * 2. 其次使用 baseUrl 字段（可能是解码后的地址）
     *
     * @param site 站点实体
     * @return 基础 API URL
     */
    fun getBaseApiUrl(site: SiteEntity): String {
        return site.api ?: site.baseUrl
    }

    /**
     * 检查站点是否支持搜索
     *
     * @param site 站点实体
     * @return 是否支持搜索
     */
    fun isSearchable(site: SiteEntity): Boolean {
        return site.searchable == 1 || site.quickSearch == 1
    }

    /**
     * 检查站点是否支持筛选
     *
     * @param site 站点实体
     * @return 是否支持筛选
     */
    fun isFilterable(site: SiteEntity): Boolean {
        return site.filterable == 1
    }

    /**
     * 检查是否为 JSON 类型站点
     *
     * @param site 站点实体
     * @return 是否为 JSON 类型
     */
    fun isJsonSite(site: SiteEntity): Boolean {
        return site.type == SITE_TYPE_JSON
    }

    /**
     * 检查是否为 XML 类型站点
     *
     * @param site 站点实体
     * @return 是否为 XML 类型
     */
    fun isXmlSite(site: SiteEntity): Boolean {
        return site.type == SITE_TYPE_XML
    }

    /**
     * 检查是否为 Spider 类型站点
     *
     * @param site 站点实体
     * @return 是否为 Spider 类型
     */
    fun isSpiderSite(site: SiteEntity): Boolean {
        return site.type == SITE_TYPE_SPIDER
    }

    /**
     * 将参数列表附加到 URL
     *
     * @param baseUrl 基础 URL
     * @param params 参数列表（格式：key=value）
     * @return 完整的 URL
     */
    private fun appendParams(baseUrl: String, params: List<String>): String {
        if (params.isEmpty()) return baseUrl

        val separator = if (baseUrl.contains("?")) "&" else "?"
        return "$baseUrl$separator${params.joinToString("&")}"
    }
}
