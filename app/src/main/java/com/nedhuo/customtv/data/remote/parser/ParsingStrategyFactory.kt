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
 * 
 * 【核心职责】
 * 根据网络响应的内容类型，自动选择合适的解析策略
 * 
 * 【策略优先级】（按顺序尝试）
 * 1. TvBoxConfigParsingStrategy - 解析TvBox JSON配置（包含sites数组）
 * 2. CmsJsonParsingStrategy - 解析CMS JSON接口（包含class和list字段）
 * 3. HtmlParsingStrategy - 解析HTML页面（默认策略）
 * 
 * 【调用链】
 * VideoRepositoryImpl.parseVideoList() → ParsingStrategyFactory.parse() → 具体策略.parse()
 * 
 * 【工作流程】
 * 1. 遍历所有策略，调用 isSupported() 检测内容是否匹配
 * 2. 找到第一个匹配的策略后立即使用
 * 3. 如果所有策略都不匹配，抛出 ParseException
 * 
 * 【设计模式】
 * - 策略模式：不同的解析策略可以独立扩展
 * - 工厂模式：统一入口，隐藏策略选择逻辑
 */
@Singleton
class ParsingStrategyFactory @Inject constructor(
    private val tvBoxConfigParsingStrategy: TvBoxConfigParsingStrategy,
    private val cmsJsonParsingStrategy: CmsJsonParsingStrategy,
    private val htmlParsingStrategy: HtmlParsingStrategy
) {

    /**
     * 所有的解析策略，按优先级排序
     * 
     * 【优先级说明】
     * - 高优先级策略先检测，匹配后立即使用
     * - 如果高优先级策略不匹配，继续尝试下一个
     * - HtmlParsingStrategy 作为兜底策略（通常最后匹配）
     */
    private val strategies: List<ParsingStrategy> by lazy {
        listOf(
            tvBoxConfigParsingStrategy,  // 优先级1: TvBox配置（最特殊）
            cmsJsonParsingStrategy,      // 优先级2: CMS JSON接口
            htmlParsingStrategy          // 优先级3: HTML页面（兜底）
        )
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
     * 
     * 【日志】
     * 建议在具体策略中添加日志，记录选择了哪个策略
     */
    suspend fun parse(content: String, url: String): ParsingResult {
        android.util.Log.d("ParsingStrategyFactory", "【策略选择】开始选择解析策略，URL: $url, 内容长度: ${content.length}")
        
        // 步骤1: 遍历策略，找到第一个支持该内容的策略
        var selectedStrategy: ParsingStrategy? = null
        var strategyIndex = 0
        
        for ((index, strategy) in strategies.withIndex()) {
            val strategyName = when (strategy) {
                is com.nedhuo.customtv.data.remote.parser.impl.TvBoxConfigParsingStrategy -> "TvBoxConfig"
                is com.nedhuo.customtv.data.remote.parser.impl.CmsJsonParsingStrategy -> "CmsJson"
                is com.nedhuo.customtv.data.remote.parser.impl.HtmlParsingStrategy -> "Html"
                else -> "Unknown"
            }
            
            android.util.Log.d("ParsingStrategyFactory", "【策略选择】尝试策略 ${index + 1}: $strategyName")
            
            if (strategy.isSupported(content, url)) {
                selectedStrategy = strategy
                strategyIndex = index + 1
                android.util.Log.i("ParsingStrategyFactory", "【策略选择】✓ 策略匹配: $strategyName (优先级 $strategyIndex)")
                break
            } else {
                android.util.Log.d("ParsingStrategyFactory", "【策略选择】✗ 策略不匹配: $strategyName")
            }
        }
        
        val strategy = selectedStrategy
            ?: throw ParseException("【解析失败】没有找到支持该内容格式的解析策略。URL: $url, 内容长度: ${content.length}, 内容预览: ${content.take(200)}")

        // 步骤2: 使用选中的策略执行解析
        android.util.Log.d("ParsingStrategyFactory", "【策略执行】开始使用选中的策略执行解析")
        return strategy.parse(content, url)
    }
}
