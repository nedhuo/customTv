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
 */
@Singleton
class TvBoxConfigParsingStrategy @Inject constructor() : ParsingStrategy {

    private val gson = Gson()

    override fun isSupported(content: String, url: String): Boolean {
        val trimmed = content.trim()
        // 简单的 JSON 特征检测
        return trimmed.startsWith("{") && trimmed.endsWith("}") && trimmed.contains("\"sites\"")
    }

    override suspend fun parse(content: String, url: String): ParsingResult {
        try {
            val config = gson.fromJson(content, TvBoxConfigDto::class.java)
            val sources = config.sites.map { site ->
                // 根据 TVBox 协议映射 VideoSource
                // 优先使用 ext 作为 URL，如果 ext 是 HTTP 链接
                // 否则使用 api 字段
                val sourceUrl = if (!site.ext.isNullOrBlank()) {
                    resolveExt(site.ext) ?: if (site.api.startsWith("http")) site.api else site.api
                } else if (site.api.startsWith("http")) {
                    site.api
                } else {
                    // 对于非标准 HTTP 链接（如 csp_XML），保留原值，后续可能需要特定的 ContentParser 处理
                    site.api
                }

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
            }
            return ParsingResult.Config(sources, config.spider, config.wallpaper)
        } catch (e: Exception) {
            throw JsonConfigException("Failed to parse TVBox JSON config", e)
        }
    }

    private fun resolveExt(ext: String): String? {
        if (ext.startsWith("http")) return ext

        // Try to decode Base64 if it's not a plain URL
        try {
            // Strategy 1: Try decoding skipping the first character
            if (ext.length > 1) {
                try {
                    val decoded = String(Base64.decode(ext.substring(1), Base64.DEFAULT))
                    if (decoded.startsWith("http")) return decoded
                } catch (e: Exception) {
                    // Ignore
                }
            }

            // Strategy 2: Try decoding the whole string
            try {
                val decoded = String(Base64.decode(ext, Base64.DEFAULT))
                if (decoded.startsWith("http")) return decoded
            } catch (e: Exception) {
                // Ignore
            }
        } catch (e: Exception) {
            // General failure
        }
        return null
    }
}
