package com.nedhuo.customtv.data.remote.parser

import com.nedhuo.customtv.data.remote.ParseException
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.data.remote.parser.base.ParsingStrategy
import com.nedhuo.customtv.data.remote.parser.impl.CmsJsonParsingStrategy
import com.nedhuo.customtv.data.remote.parser.impl.HtmlParsingStrategy
import com.nedhuo.customtv.data.remote.parser.impl.TvBoxConfigParsingStrategy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 解析策略工厂
 * 负责根据内容或 URL 选择合适的解析策略
 */
@Singleton
class ParsingStrategyFactory @Inject constructor(
    private val tvBoxConfigParsingStrategy: TvBoxConfigParsingStrategy,
    private val cmsJsonParsingStrategy: CmsJsonParsingStrategy,
    private val htmlParsingStrategy: HtmlParsingStrategy
) {

    /**
     * 所有的解析策略，按优先级排序
     */
    private val strategies: List<ParsingStrategy> by lazy {
        listOf(
            tvBoxConfigParsingStrategy,
            cmsJsonParsingStrategy,
            htmlParsingStrategy
        )
    }

    /**
     * 执行解析
     * 自动选择合适的策略
     */
    suspend fun parse(content: String, url: String): ParsingResult {
        // 1. 遍历策略找到支持的一个
        val strategy = strategies.firstOrNull { it.isSupported(content, url) }
            ?: throw ParseException("No supported parsing strategy found for content")

        // 2. 执行解析
        return strategy.parse(content, url)
    }
}
