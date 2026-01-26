package com.nedhuo.customtv.data.remote.parser.impl

import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import com.nedhuo.customtv.data.remote.JsonConfigException
import com.nedhuo.customtv.data.remote.model.TvBoxConfigDto
import com.nedhuo.customtv.data.remote.model.TvBoxSiteDto
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.data.remote.parser.base.ParsingStrategy
import com.nedhuo.customtv.domain.model.VideoSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TVBox JSON 配置解析策略
 * 
 * 【适用场景】
 * 解析TvBox格式的JSON配置源（如 http://www.meowtv.vip）
 * 
 * 【配置格式特征】
 * {
 *   "sites": [...],      // 站点列表（必需）
 *   "spider": "...",     // 爬虫脚本（可选）
 *   "wallpaper": "..."   // 壁纸URL（可选）
 * }
 * 
 * 【调用链】
 * InitializeDefaultSourceUseCase → parseVideoList(配置URL) → ParsingStrategyFactory → TvBoxConfigParsingStrategy
 * 
 * 【解析流程】
 * 1. 检测内容是否为TvBox配置格式（包含"sites"字段）
 * 2. JSON反序列化为TvBoxConfigDto
 * 3. 将每个site转换为VideoSource（Domain模型）
 * 4. 处理ext字段（可能是Base64编码的URL）
 * 5. 返回ParsingResult.Config（包含站点列表）
 * 
 * 【URL解析规则】
 * - 优先使用ext字段（如果存在且是HTTP链接或可解码为HTTP链接）
 * - 否则使用api字段
 * - 如果api不是HTTP链接（如csp_XML），保留原值
 */
@Singleton
class TvBoxConfigParsingStrategy @Inject constructor() : ParsingStrategy {

    companion object {
        private const val TAG = "TvBoxConfigParser"
    }

    private val gson = Gson()

    /**
     * 检测内容是否支持TvBox配置格式
     * 
     * 【检测规则】
     * 1. 必须是JSON格式（以{开头，以}结尾）
     * 2. 必须包含"sites"字段
     * 
     * 【注意】
     * - 这是简单的字符串检测，不进行完整的JSON解析
     * - 如果内容格式不标准，可能在parse()时抛出异常
     */
    override fun isSupported(content: String, url: String): Boolean {
        val trimmed = content.trim()
        // 简单的 JSON 特征检测
        val isJson = trimmed.startsWith("{") && trimmed.endsWith("}")
        val hasSites = trimmed.contains("\"sites\"")
        return isJson && hasSites
    }

    /**
     * 解析TvBox配置JSON
     */
    override suspend fun parse(content: String, url: String): ParsingResult {
        Log.d(TAG, "【TvBox配置解析】开始解析")
        Log.d(TAG, "  URL: $url")
        Log.d(TAG, "  内容长度: ${content.length}")

        try {
            // 步骤1: JSON反序列化
            Log.d(TAG, "【JSON反序列化】开始...")
            val config: TvBoxConfigDto
            try {
                config = gson.fromJson(content, TvBoxConfigDto::class.java)
            } catch (e: Exception) {
                Log.e(TAG, "【JSON反序列化失败】")
                Log.e(TAG, "  错误类型: ${e.javaClass.simpleName}")
                Log.e(TAG, "  错误信息: ${e.message}")
                Log.e(TAG, "  内容预览: ${content.take(300)}")
                throw JsonConfigException("JSON反序列化失败: ${e.message}", e)
            }

            // 检查解析结果
            if (config.sites.isEmpty()) {
                Log.e(TAG, "【解析结果异常】sites数组为空")
                Log.e(TAG, "  内容预览: ${content.take(500)}")
                throw JsonConfigException("TvBox配置的sites数组为空")
            }

            Log.i(TAG, "【JSON解析成功】")
            Log.i(TAG, "  站点数量: ${config.sites.size}")
            Log.i(TAG, "  spider: ${config.spider?.take(100) ?: "无"}")
            Log.i(TAG, "  wallpaper: ${config.wallpaper ?: "无"}")

            // 步骤2: 将每个site转换为VideoSource
            Log.d(TAG, "【站点转换】开始转换 ${config.sites.size} 个站点...")

            val sources = config.sites.mapIndexed { index, site ->
                try {
                    val sourceUrl = resolveSourceUrl(site, index)
                    VideoSource(
                        id = site.key,
                        tvBoxSourceId = url,
                        name = site.name,
                        baseUrl = sourceUrl,
                        isEnabled = true,
                        priority = 0,
                        type = site.type,
                        api = site.api,
                        ext = site.ext,
                        jar = site.jar,
                        playerType = site.playerType,
                        searchable = site.searchable,
                        quickSearch = site.quickSearch,
                        filterable = site.filterable,
                        categories = site.categories
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "【站点转换警告】站点 ${index + 1} (${site.name}) 转换出错: ${e.message}")
                    // 返回一个基本的VideoSource
                    VideoSource(
                        id = site.key,
                        tvBoxSourceId = url,
                        name = site.name,
                        baseUrl = site.api,
                        type = site.type,
                        api = site.api
                    )
                }
            }

            Log.i(TAG, "【站点转换完成】共 ${sources.size} 个站点")

            // 输出站点统计信息
            val typeStats = sources.groupBy { it.type }.mapValues { it.value.size }
            Log.d(TAG, "  站点类型分布: $typeStats")
            Log.d(TAG, "  可搜索站点: ${sources.count { it.searchable == 1 }}")

            // 输出前5个站点详情
            sources.take(5).forEachIndexed { index, source ->
                Log.d(TAG, "  站点${index + 1}: ${source.name}")
                Log.d(TAG, "    ID: ${source.id}, type: ${source.type}")
                Log.d(TAG, "    baseUrl: ${source.baseUrl.take(80)}")
            }
            if (sources.size > 5) {
                Log.d(TAG, "  ... 还有 ${sources.size - 5} 个站点")
            }

            return ParsingResult.Config(sources, config.spider, config.wallpaper)

        } catch (e: JsonConfigException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "【TvBox配置解析失败】")
            Log.e(TAG, "  URL: $url")
            Log.e(TAG, "  错误类型: ${e.javaClass.simpleName}")
            Log.e(TAG, "  错误信息: ${e.message}")
            Log.e(TAG, "  内容预览: ${content.take(300)}")
            Log.e(TAG, "【详细堆栈】", e)
            throw JsonConfigException("TvBox配置解析失败: ${e.message}", e)
        }
    }

    /**
     * 解析站点的URL
     */
    private fun resolveSourceUrl(site: TvBoxSiteDto, index: Int): String {
        // 优先级: ext（解码后） > api（如果是HTTP） > api（原值）
        if (!site.ext.isNullOrBlank()) {
            val decodedExt = resolveExt(site.ext)
            if (decodedExt != null) {
                Log.d(TAG, "  站点${index + 1} ext解码: ${site.ext.take(30)}... → ${decodedExt.take(50)}")
                return decodedExt
            }
        }
        return site.api
    }

    /**
     * 解析ext字段（可能是Base64编码的URL）
     * 
     * 【ext字段格式】
     * - 直接URL: "http://example.com/api" → 直接返回
     * - Base64编码（跳过首字符）: "XaHR0cDovL2V4YW1wbGUuY29tL2FwaQ==" → 解码后返回
     * - Base64编码（完整）: "aHR0cDovL2V4YW1wbGUuY29tL2FwaQ==" → 解码后返回
     * 
     * 【解码策略】
     * 1. 如果ext已经是HTTP链接，直接返回
     * 2. 尝试跳过首字符后Base64解码（常见混淆方式）
     * 3. 尝试完整字符串Base64解码
     * 4. 如果解码结果不是HTTP链接，返回null
     * 
     * 【返回值】
     * - String: 解码后的HTTP URL
     * - null: 无法解码或解码结果不是HTTP链接
     * 
     * 【注意】
     * - 某些TvBox配置会使用Base64编码来隐藏真实URL
     * - 解码失败不会抛出异常，只返回null
     */
    private fun resolveExt(ext: String): String? {
        // 策略1: 如果ext已经是HTTP链接，直接返回
        if (ext.startsWith("http")) return ext

        // 策略2: 尝试Base64解码
        try {
            // 策略2.1: 跳过首字符后解码（常见混淆方式，首字符可能是随机字符）
            if (ext.length > 1) {
                try {
                    val decoded = String(Base64.decode(ext.substring(1), Base64.DEFAULT))
                    if (decoded.startsWith("http")) return decoded
                } catch (e: Exception) {
                    // 解码失败，继续尝试下一个策略
                }
            }

            // 策略2.2: 完整字符串解码
            try {
                val decoded = String(Base64.decode(ext, Base64.DEFAULT))
                if (decoded.startsWith("http")) return decoded
            } catch (e: Exception) {
                // 解码失败
            }
        } catch (e: Exception) {
            // 通用异常处理
        }
        
        // 所有策略都失败，返回null
        return null
    }
}
