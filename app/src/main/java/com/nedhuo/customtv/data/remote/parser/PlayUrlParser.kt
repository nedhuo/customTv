package com.nedhuo.customtv.data.remote.parser

import javax.inject.Inject
import javax.inject.Singleton

/**
 * 播放URL解析器
 *
 * 【功能概述】
 * 解析 CMS 接口返回的播放URL字符串（vod_play_url），
 * 将其转换为结构化的播放源和剧集列表。
 *
 * 【播放URL格式说明】
 *
 * 1. vod_play_from 字段（播放线路来源）:
 *    格式: "线路1$$$线路2$$$线路3"
 *    示例: "优酷$$$腾讯$$$爱奇艺"
 *
 * 2. vod_play_url 字段（播放链接）:
 *    格式: "线路1的剧集列表$$$线路2的剧集列表$$$线路3的剧集列表"
 *
 * 3. 每条线路的剧集列表格式:
 *    格式: "第1集$url1#第2集$url2#第3集$url3"
 *    示例: "第01集$https://xxx/01.m3u8#第02集$https://xxx/02.m3u8"
 *
 * 【完整示例】
 * vod_play_from: "优酷$$$m3u8"
 * vod_play_url: "第1集$http://youku/1.m3u8#第2集$http://youku/2.m3u8$$$第1集$http://m3u8/1.m3u8#第2集$http://m3u8/2.m3u8"
 *
 * 【分隔符说明】
 * - "$$$": 多线路分隔符（不同播放源之间）
 * - "#": 剧集分隔符（同一线路内不同剧集之间）
 * - "$": 剧集名称和URL分隔符
 */
@Singleton
class PlayUrlParser @Inject constructor() {

    companion object {
        /**
         * 线路分隔符（三个美元符号）
         */
        private const val SOURCE_SEPARATOR: String = "\$\$\$"

        /**
         * 剧集分隔符（井号）
         */
        private const val EPISODE_SEPARATOR: String = "#"

        /**
         * 名称与URL分隔符（单个美元符号）
         */
        private const val NAME_URL_SEPARATOR: String = "\$"
    }

    /**
     * 解析播放URL
     *
     * 【输入】
     * @param playFrom 播放线路来源字符串（vod_play_from）
     * @param playUrl 播放URL字符串（vod_play_url）
     *
     * 【输出】
     * @return 播放源列表，每个播放源包含名称和剧集列表
     *
     * 【解析流程】
     * 1. 按 "$$$" 分割线路来源名称
     * 2. 按 "$$$" 分割播放URL
     * 3. 逐一配对线路名称和URL
     * 4. 解析每条线路的剧集列表
     */
    fun parse(playFrom: String?, playUrl: String?): List<PlaySource> {
        if (playUrl.isNullOrBlank()) {
            return emptyList()
        }

        // 分割线路来源名称
        val sourceNames = playFrom?.split(SOURCE_SEPARATOR)
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        // 分割播放URL
        val sourceUrls = playUrl.split(SOURCE_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // 构建播放源列表
        return sourceUrls.mapIndexed { index, urlsString ->
            val sourceName = sourceNames.getOrElse(index) { "线路${index + 1}" }
            val episodes = parseEpisodes(urlsString)

            PlaySource(
                name = sourceName,
                episodes = episodes,
                index = index
            )
        }.filter { it.episodes.isNotEmpty() }
    }

    /**
     * 解析简化格式的播放URL（只有URL，没有线路来源）
     *
     * 【适用场景】
     * 当接口只返回 vod_play_url，没有返回 vod_play_from 时使用
     *
     * @param playUrl 播放URL字符串
     * @return 播放源列表
     */
    fun parseSimple(playUrl: String?): List<PlaySource> {
        return parse(null, playUrl)
    }

    /**
     * 解析单条线路的剧集列表
     *
     * 【输入格式】
     * "第1集$url1#第2集$url2#第3集$url3"
     *
     * 【输出】
     * Episode 对象列表
     *
     * @param urlsString 单条线路的剧集URL字符串
     * @return 剧集列表
     */
    private fun parseEpisodes(urlsString: String): List<Episode> {
        if (urlsString.isBlank()) {
            return emptyList()
        }

        return urlsString.split(EPISODE_SEPARATOR)
            .mapIndexedNotNull { index, episodeString ->
                parseEpisode(episodeString, index)
            }
    }

    /**
     * 解析单个剧集
     *
     * 【输入格式】
     * - 标准格式: "第1集$url"
     * - 只有URL格式: "url"（会自动生成名称）
     *
     * @param episodeString 单个剧集字符串
     * @param index 剧集索引（用于自动生成名称）
     * @return Episode 对象，解析失败返回 null
     */
    private fun parseEpisode(episodeString: String, index: Int): Episode? {
        val trimmed = episodeString.trim()
        if (trimmed.isBlank()) {
            return null
        }

        // 查找分隔符位置
        val separatorIndex = trimmed.indexOf(NAME_URL_SEPARATOR)

        return if (separatorIndex > 0) {
            // 标准格式: "名称$URL"
            val name = trimmed.substring(0, separatorIndex).trim()
            val url = trimmed.substring(separatorIndex + 1).trim()

            if (url.isBlank()) {
                null
            } else {
                Episode(
                    name = name.ifBlank { "第${index + 1}集" },
                    url = url,
                    index = index
                )
            }
        } else {
            // 只有URL格式（或者没有分隔符的完整URL）
            // 检查是否为有效URL
            if (trimmed.startsWith("http") || trimmed.startsWith("//")) {
                Episode(
                    name = "第${index + 1}集",
                    url = trimmed,
                    index = index
                )
            } else {
                null
            }
        }
    }

    /**
     * 获取第一条线路的第一个剧集URL
     *
     * 【适用场景】
     * 快速获取默认播放地址
     *
     * @param playFrom 播放线路来源字符串
     * @param playUrl 播放URL字符串
     * @return 第一个可用的播放URL，没有则返回 null
     */
    fun getFirstPlayUrl(playFrom: String?, playUrl: String?): String? {
        val sources = parse(playFrom, playUrl)
        return sources.firstOrNull()?.episodes?.firstOrNull()?.url
    }

    /**
     * 检查是否有多条线路
     *
     * @param playUrl 播放URL字符串
     * @return 是否包含多条线路
     */
    fun hasMultipleSources(playUrl: String?): Boolean {
        return playUrl?.contains(SOURCE_SEPARATOR) == true
    }

    /**
     * 获取线路数量
     *
     * @param playUrl 播放URL字符串
     * @return 线路数量
     */
    fun getSourceCount(playUrl: String?): Int {
        if (playUrl.isNullOrBlank()) return 0
        return playUrl.split(SOURCE_SEPARATOR).filter { it.isNotBlank() }.size
    }
}

/**
 * 播放源数据模型
 *
 * 表示一条播放线路（如：优酷、腾讯、m3u8等）
 *
 * @param name 线路名称
 * @param episodes 剧集列表
 * @param index 线路索引（用于排序）
 */
data class PlaySource(
    val name: String,
    val episodes: List<Episode>,
    val index: Int = 0
)

/**
 * 剧集数据模型
 *
 * 表示单个剧集/集数
 *
 * @param name 剧集名称（如：第1集、第2集）
 * @param url 播放URL
 * @param index 剧集索引（用于排序）
 */
data class Episode(
    val name: String,
    val url: String,
    val index: Int = 0
)
