package com.nedhuo.customtv.data.remote.parser.impl

import com.nedhuo.customtv.data.remote.HtmlParser
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.data.remote.parser.base.ParsingStrategy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 默认 HTML 解析策略
 * 复用现有的 HtmlParser 逻辑
 */
@Singleton
class HtmlParsingStrategy @Inject constructor(
    private val htmlParser: HtmlParser
) : ParsingStrategy {

    override fun isSupported(content: String, url: String): Boolean {
        // 默认策略：如果不是 JSON，就假设是 HTML
        // 这里可以增强判断，例如检查 <!DOCTYPE html> 或 <html> 标签
        val trimmed = content.trim()
        return trimmed.contains("<html", ignoreCase = true) || 
               trimmed.contains("<!DOCTYPE", ignoreCase = true) ||
               url.contains(".html") || 
               url.contains(".php") // 许多 CMS 使用 PHP
    }

    override suspend fun parse(content: String, url: String): ParsingResult {
        // HtmlParser 是同步的，这里直接调用
        val result = htmlParser.parseVideoList(content, url)
        return ParsingResult.Content(result)
    }
}
