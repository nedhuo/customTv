package com.nedhuo.customtv.data.remote.parser.impl

import com.google.gson.Gson
import com.nedhuo.customtv.data.remote.ParseException
import com.nedhuo.customtv.data.remote.model.CmsResponseDto
import com.nedhuo.customtv.data.remote.parser.base.ParsingResult
import com.nedhuo.customtv.data.remote.parser.base.ParsingStrategy
import com.nedhuo.customtv.domain.model.PageInfo
import com.nedhuo.customtv.domain.model.ParseResult
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoCategory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * CMS JSON 接口解析策略 (Type 1)
 */
@Singleton
class CmsJsonParsingStrategy @Inject constructor() : ParsingStrategy {

    private val gson = Gson()

    override fun isSupported(content: String, url: String): Boolean {
        val trimmed = content.trim()
        // 特征检测：必须是 JSON，且包含 class 和 list 字段
        return trimmed.startsWith("{") && trimmed.endsWith("}") && 
               trimmed.contains("\"class\"") && trimmed.contains("\"list\"")
    }

    override suspend fun parse(content: String, url: String): ParsingResult {
        try {
            val response = gson.fromJson(content, CmsResponseDto::class.java)
            
            val categories = response.categories.map { 
                VideoCategory(
                    id = it.typeId,
                    name = it.typeName,
                    url = url, // 分类 URL 通常是 API 地址 + filter
                    description = null
                )
            }

            val videos = response.videos.map { dto ->
                Video(
                    id = dto.vodId,
                    title = dto.vodName,
                    url = url, // 详情页 URL 这里用 API 地址代替
                    thumbnailUrl = dto.vodPic,
                    duration = null,
                    description = dto.vodBlurb ?: dto.vodContent,
                    category = dto.typeName ?: categories.find { it.id == dto.typeId }?.name,
                    playUrl = dto.vodPlayUrl, // 这里存储原始播放列表字符串
                    sourceUrl = url
                )
            }

            val pageInfo = PageInfo(
                currentPage = response.page?.toIntOrNull() ?: 1,
                totalPages = response.pageCount,
                totalItems = response.total,
                hasNextPage = (response.page?.toIntOrNull() ?: 1) < response.pageCount,
                hasPreviousPage = (response.page?.toIntOrNull() ?: 1) > 1
            )

            return ParsingResult.Content(
                ParseResult(
                    sourceUrl = url,
                    videos = videos,
                    categories = categories,
                    pageInfo = pageInfo,
                    isConfig = false
                )
            )
        } catch (e: Exception) {
            throw ParseException("Failed to parse CMS JSON content", e)
        }
    }
}
