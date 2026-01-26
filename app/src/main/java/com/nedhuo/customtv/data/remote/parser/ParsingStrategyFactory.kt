package com.nedhuo.customtv.data.remote.parser

import com.nedhuo.customtv.data.remote.ParseException
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.data.remote.parser.base.ParsingStrategy
import com.nedhuo.customtv.data.remote.parser.impl.CmsJsonParsingStrategy
import com.nedhuo.customtv.data.remote.parser.impl.HtmlParsingStrategy
import com.nedhuo.customtv.data.remote.parser.impl.SpiderParsingStrategy
import com.nedhuo.customtv.data.remote.parser.impl.TvBoxConfigParsingStrategy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 解析策略工厂
 *
 * 【核心职责】
 * 根据网络响应的内容类型，自动选择合适的解析策略
 *
 * 【策略优先级】（按顺序尝试）
 * 1. TvBoxConfigParsingStrategy - 解析TvBox JSON配置（包含sites数组）
 * 2. SpiderParsingStrategy - 解析Spider类型站点（drpy/csp_格式）
 * 3. CmsJsonParsingStrategy - 解析CMS JSON接口（包含class和list字段）
 * 4. HtmlParsingStrategy - 解析HTML页面（默认策略）
 */
@Singleton
class ParsingStrategyFactory @Inject constructor(
    private val tvBoxConfigParsingStrategy: TvBoxConfigParsingStrategy,
    private val spiderParsingStrategy: SpiderParsingStrategy,
    private val cmsJsonParsingStrategy: CmsJsonParsingStrategy,
    private val htmlParsingStrategy: HtmlParsingStrategy
) {

    /**
     * 所有的解析策略，按优先级排序
     */
    private val strategies: List<ParsingStrategy> by lazy {
        listOf(
            tvBoxConfigParsingStrategy,
            spiderParsingStrategy,
            cmsJsonParsingStrategy,
            htmlParsingStrategy
        )
    }

    /**
     * 获取策略名称
     */
    private fun getStrategyName(strategy: ParsingStrategy): String {
        return when (strategy) {
            is TvBoxConfigParsingStrategy -> "TvBoxConfig"
            is SpiderParsingStrategy -> "Spider"
            is CmsJsonParsingStrategy -> "CmsJson"
            is HtmlParsingStrategy -> "Html"
            else -> "Unknown"
        }
    }

    /**
     * 获取策略检测不匹配的原因
     */
    private fun getCheckReason(strategy: ParsingStrategy, content: String): String {
        val trimmed = content.trim()
        return when (strategy) {
            is TvBoxConfigParsingStrategy -> {
                when {
                    !trimmed.startsWith("{") -> "不是JSON对象"
                    !trimmed.contains("\"sites\"") -> "缺少sites字段"
                    else -> "未知原因"
                }
            }
            is SpiderParsingStrategy -> {
                when {
                    !trimmed.startsWith("{") && !trimmed.startsWith("[") -> "不是JSON格式"
                    !trimmed.contains("drpy") && !trimmed.contains("homeVod") &&
                        !trimmed.contains("vod_list") -> "不是drpy/Spider格式"
                    else -> "未知原因"
                }
            }
            is CmsJsonParsingStrategy -> {
                when {
                    !trimmed.startsWith("{") -> "不是JSON对象"
                    !trimmed.contains("\"list\"") -> "缺少list字段"
                    else -> "未知原因"
                }
            }
            is HtmlParsingStrategy -> {
                when {
                    trimmed.isEmpty() -> "内容为空"
                    else -> "未知原因"
                }
            }
            else -> "未知策略"
        }
    }

    /**
     * 执行解析
     *
     * 【参数】
     * @param content 网络响应的原始内容（HTML/JSON字符串）
     * @param url 请求的URL（用于辅助判断内容类型）
     *
     * 【返回值】
     * - ParsingResult.Config: TvBox配置解析结果（包含站点列表）
     * - ParsingResult.Content: 视频内容解析结果（包含视频列表）
     *
     * 【异常】
     * - ParseException: 所有策略都不支持该内容格式
     */
    suspend fun parse(content: String, url: String): ParsingResult {
        ParsingLogger.logStrategySelectionStart(url, content.length)

        // 检测内容类型并记录
        val contentType = ParsingLogger.detectContentType(content)
        ParsingLogger.logStrategyCheck("内容类型检测", true, contentType)

        // 检查是否有错误响应
        val jsonError = ParsingLogger.extractJsonError(content)
        if (jsonError != null) {
            ParsingLogger.logStrategyCheck("JSON错误检测", false, "服务器返回错误: $jsonError")
        }

        // 遍历策略，找到第一个支持该内容的策略
        var selectedStrategy: ParsingStrategy? = null
        var selectedStrategyName: String = ""

        for (strategy in strategies) {
            val strategyName = getStrategyName(strategy)
            val isSupported = strategy.isSupported(content, url)

            if (isSupported) {
                selectedStrategy = strategy
                selectedStrategyName = strategyName
                ParsingLogger.logStrategyCheck(strategyName, true)
                ParsingLogger.logStrategySelected(strategyName)
                break
            } else {
                val reason = getCheckReason(strategy, content)
                ParsingLogger.logStrategyCheck(strategyName, false, reason)
            }
        }

        // 没有找到匹配的策略
        if (selectedStrategy == null) {
            ParsingLogger.logNoStrategyMatched(url, content)
            throw ParseException(
                "没有找到支持该内容格式的解析策略。\n" +
                    "URL: $url\n" +
                    "内容类型: $contentType\n" +
                    "内容长度: ${content.length}\n" +
                    "内容预览: ${content.take(300)}"
            )
        }

        // 执行解析
        ParsingLogger.logParseStart(selectedStrategyName, url)

        return try {
            val result = selectedStrategy.parse(content, url)

            // 记录解析成功
            when (result) {
                is ParsingResult.Config -> {
                    ParsingLogger.logParseSuccess(
                        selectedStrategyName,
                        siteCount = result.sources.size,
                        isConfig = true
                    )
                }
                is ParsingResult.Content -> {
                    ParsingLogger.logParseSuccess(
                        selectedStrategyName,
                        videoCount = result.result.videos.size,
                        categoryCount = result.result.categories.size
                    )
                }
            }

            result
        } catch (e: Exception) {
            ParsingLogger.logParseError(selectedStrategyName, url, e, content)
            throw e
        }
    }
}
