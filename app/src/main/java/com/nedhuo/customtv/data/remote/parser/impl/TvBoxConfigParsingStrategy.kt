package com.nedhuo.customtv.data.remote.parser.impl

import android.util.Base64
import com.google.gson.Gson
import com.nedhuo.customtv.data.remote.JsonConfigException
import com.nedhuo.customtv.data.remote.model.TvBoxConfigDto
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
     * 
     * 【输入】
     * @param content JSON字符串（TvBox配置格式）
     * @param url 配置源URL（用作tvBoxSourceId）
     * 
     * 【输出】
     * ParsingResult.Config - 包含站点列表、spider、wallpaper
     * 
     * 【异常】
     * JsonConfigException - JSON解析失败或格式不正确
     * 
     * 【数据转换】
     * TvBoxConfigDto.sites → List<VideoSource>
     * - site.key → VideoSource.id
     * - site.name → VideoSource.name
     * - site.ext/api → VideoSource.baseUrl（经过resolveExt处理）
     * - 其他字段直接映射
     */
    override suspend fun parse(content: String, url: String): ParsingResult {
        android.util.Log.d("TvBoxConfigParser", "【TvBox配置解析】开始解析，URL: $url")
        try {
            // 步骤1: JSON反序列化
            android.util.Log.d("TvBoxConfigParser", "【TvBox配置解析】开始JSON反序列化")
            val config = gson.fromJson(content, TvBoxConfigDto::class.java)
            android.util.Log.i("TvBoxConfigParser", "【TvBox配置解析】JSON解析成功，站点数量: ${config.sites.size}, spider: ${config.spider}, wallpaper: ${config.wallpaper}")
            
            // 步骤2: 将每个site转换为VideoSource
            android.util.Log.d("TvBoxConfigParser", "【TvBox配置解析】开始转换站点列表，原始站点数量: ${config.sites.size}")
            
            // 输出原始站点数据示例（前3个）
            config.sites.take(3).forEachIndexed { index, site ->
                android.util.Log.d("TvBoxConfigParser", "【原始站点数据示例 ${index + 1}】key: ${site.key}, name: ${site.name}, type: ${site.type}, api: ${site.api}, ext: ${site.ext?.take(50) ?: "null"}, searchable: ${site.searchable}, categories: ${site.categories?.size ?: 0}")
            }
            
            val sources = config.sites.mapIndexed { index, site ->
                // 步骤2.1: 确定站点的baseUrl
                // 优先级: ext（解码后） > api（如果是HTTP） > api（原值）
                val originalExt = site.ext
                val originalApi = site.api
                val sourceUrl = if (!site.ext.isNullOrBlank()) {
                    // 尝试解码ext字段（可能是Base64编码的URL）
                    val decodedExt = resolveExt(site.ext)
                    if (decodedExt != null) {
                        android.util.Log.d("TvBoxConfigParser", "【站点 ${index + 1}】ext字段解码成功: ${site.ext.take(30)}... → $decodedExt")
                        decodedExt
                    } else {
                        android.util.Log.d("TvBoxConfigParser", "【站点 ${index + 1}】ext字段解码失败，使用api字段")
                        if (site.api.startsWith("http")) site.api else site.api
                    }
                } else if (site.api.startsWith("http")) {
                    // api字段是HTTP链接，直接使用
                    android.util.Log.d("TvBoxConfigParser", "【站点 ${index + 1}】使用api字段（HTTP链接）: ${site.api}")
                    site.api
                } else {
                    // 非标准格式（如csp_XML），保留原值
                    android.util.Log.d("TvBoxConfigParser", "【站点 ${index + 1}】使用api字段（非标准格式）: ${site.api}")
                    site.api
                }

                // 步骤2.2: 构建VideoSource对象
                VideoSource(
                    id = site.key,                    // 站点唯一标识
                    tvBoxSourceId = url,              // 所属TvBoxSource的ID（配置URL）
                    name = site.name,                 // 站点名称
                    baseUrl = sourceUrl,              // 站点API URL（用于解析视频）
                    isEnabled = true,                 // 默认启用
                    priority = 0,                     // 默认优先级
                    type = site.type,                 // 站点类型
                    api = site.api,                   // 原始api字段
                    ext = site.ext,                   // 原始ext字段
                    jar = site.jar,                   // jar文件URL
                    playerType = site.playerType,      // 播放器类型
                    searchable = site.searchable,      // 是否可搜索
                    quickSearch = site.quickSearch,     // 是否支持快速搜索
                    filterable = site.filterable,      // 是否可筛选
                    categories = site.categories       // 分类列表
                )
            }
            
            android.util.Log.d("TvBoxConfigParser", "【TvBox配置解析】站点转换完成，共 ${sources.size} 个站点")
            // 输出转换后的站点数据示例（前5个）
            sources.take(5).forEachIndexed { index, source ->
                android.util.Log.i("TvBoxConfigParser", "【转换后站点数据示例 ${index + 1}】ID: ${source.id}, 名称: ${source.name}, baseUrl: ${source.baseUrl}, type: ${source.type}, searchable: ${source.searchable}, categories: ${source.categories?.size ?: 0}")
            }
            if (sources.size > 5) {
                android.util.Log.d("TvBoxConfigParser", "【站点信息】... 还有 ${sources.size - 5} 个站点未显示")
            }
            
            // 步骤3: 返回配置解析结果
            android.util.Log.i("TvBoxConfigParser", "【TvBox配置解析】解析完成，返回配置结果")
            return ParsingResult.Config(sources, config.spider, config.wallpaper)
        } catch (e: Exception) {
            android.util.Log.e("TvBoxConfigParser", "【TvBox配置解析失败】URL: $url, 错误: ${e.message}", e)
            throw JsonConfigException("【TvBox配置解析失败】JSON格式错误或缺少必需字段", e)
        }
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
