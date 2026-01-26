package com.nedhuo.customtv.data.remote.parser.impl

import com.nedhuo.customtv.data.remote.HtmlParser
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.data.remote.parser.base.ParsingStrategy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * HTML 解析策略（兜底策略）
 * 
 * 【适用场景】
 * 解析HTML格式的视频网站页面（当TvBox配置和CMS JSON都不匹配时使用）
 * 
 * 【调用链】
 * VideoRepositoryImpl.parseVideoList() → ParsingStrategyFactory → HtmlParsingStrategy
 * 
 * 【检测规则】
 * 1. 内容包含HTML标签（<html>或<!DOCTYPE>）
 * 2. URL包含.html或.php扩展名
 * 3. 作为兜底策略，如果前两个策略都不匹配，默认使用此策略
 * 
 * 【解析流程】
 * 1. 检测内容是否为HTML格式
 * 2. 调用HtmlParser.parseVideoList()解析HTML
 * 3. 返回ParsingResult.Content（包含视频列表）
 * 
 * 【注意】
 * - 这是兜底策略，优先级最低
 * - 如果TvBox配置和CMS JSON都不匹配，会尝试HTML解析
 * - HTML解析的准确性取决于HtmlParser的实现
 */
@Singleton
class HtmlParsingStrategy @Inject constructor(
    private val htmlParser: HtmlParser
) : ParsingStrategy {

    /**
     * 检测内容是否支持HTML格式
     * 
     * 【检测规则】
     * 1. 内容包含<html>标签（不区分大小写）
     * 2. 内容包含<!DOCTYPE>声明
     * 3. URL包含.html扩展名
     * 4. URL包含.php扩展名（许多CMS使用PHP）
     * 
     * 【注意】
     * - 这是兜底策略，检测规则相对宽松
     * - 如果前两个策略都不匹配，通常会匹配此策略
     */
    override fun isSupported(content: String, url: String): Boolean {
        val trimmed = content.trim()
        // 检测HTML特征
        val hasHtmlTag = trimmed.contains("<html", ignoreCase = true)
        val hasDoctype = trimmed.contains("<!DOCTYPE", ignoreCase = true)
        val hasHtmlExt = url.contains(".html")
        val hasPhpExt = url.contains(".php")  // 许多 CMS 使用 PHP
        
        return hasHtmlTag || hasDoctype || hasHtmlExt || hasPhpExt
    }

    /**
     * 解析HTML内容
     * 
     * 【输入】
     * @param content HTML字符串
     * @param url 页面URL
     * 
     * 【输出】
     * ParsingResult.Content - 包含视频列表
     * 
     * 【实现】
     * - 委托给HtmlParser.parseVideoList()处理
     * - HtmlParser负责具体的HTML解析逻辑（如Jsoup解析）
     */
    override suspend fun parse(content: String, url: String): ParsingResult {
        android.util.Log.d("HtmlParser", "【HTML解析】开始解析，URL: $url, 内容长度: ${content.length}")
        // HtmlParser 是同步的，这里直接调用
        val result = htmlParser.parseVideoList(content, url)
        android.util.Log.i("HtmlParser", "【HTML解析】解析完成，返回 ${result.videos.size} 个视频，${result.categories.size} 个分类")
        return ParsingResult.Content(result)
    }
}
