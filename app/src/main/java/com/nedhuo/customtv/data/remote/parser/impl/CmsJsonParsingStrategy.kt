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
 * CMS JSON 接口解析策略
 * 
 * 【适用场景】
 * 解析CMS系统的JSON API接口（如影视CMS、苹果CMS等）
 * 
 * 【JSON格式特征】
 * {
 *   "class": [...],      // 分类列表（必需）
 *   "list": [...],       // 视频列表（必需）
 *   "page": 1,           // 当前页码
 *   "pagecount": 10,     // 总页数
 *   "total": 100         // 总记录数
 * }
 * 
 * 【调用链】
 * VideoListViewModel.parseCurrentSiteData() → parseVideoList(站点API URL) → 
 * ParsingStrategyFactory → CmsJsonParsingStrategy
 * 
 * 【解析流程】
 * 1. 检测内容是否为CMS JSON格式（包含"class"和"list"字段）
 * 2. JSON反序列化为CmsResponseDto
 * 3. 转换分类列表（class → VideoCategory）
 * 4. 转换视频列表（list → Video）
 * 5. 构建分页信息（PageInfo）
 * 6. 返回ParsingResult.Content（包含视频列表）
 * 
 * 【数据映射】
 * - class[].typeId → VideoCategory.id
 * - class[].typeName → VideoCategory.name
 * - list[].vodId → Video.id
 * - list[].vodName → Video.title
 * - list[].vodPic → Video.thumbnailUrl
 * - list[].vodPlayUrl → Video.playUrl（原始播放列表字符串）
 */
@Singleton
class CmsJsonParsingStrategy @Inject constructor() : ParsingStrategy {

    private val gson = Gson()

    /**
     * 检测内容是否支持CMS JSON格式
     * 
     * 【检测规则】
     * 1. 必须是JSON格式（以{开头，以}结尾）
     * 2. 必须包含"class"字段（分类列表）
     * 3. 必须包含"list"字段（视频列表）
     * 
     * 【注意】
     * - 这是简单的字符串检测，不进行完整的JSON解析
     * - 如果内容格式不标准，可能在parse()时抛出异常
     */
    override fun isSupported(content: String, url: String): Boolean {
        val trimmed = content.trim()
        // 特征检测：必须是 JSON，且包含 class 和 list 字段
        val isJson = trimmed.startsWith("{") && trimmed.endsWith("}")
        val hasClass = trimmed.contains("\"class\"")
        val hasList = trimmed.contains("\"list\"")
        return isJson && hasClass && hasList
    }

    /**
     * 解析CMS JSON内容
     * 
     * 【输入】
     * @param content JSON字符串（CMS格式）
     * @param url API请求URL
     * 
     * 【输出】
     * ParsingResult.Content - 包含视频列表、分类列表、分页信息
     * 
     * 【异常】
     * ParseException - JSON解析失败或格式不正确
     * 
     * 【数据转换流程】
     * 1. JSON → CmsResponseDto
     * 2. response.categories → List<VideoCategory>
     * 3. response.videos → List<Video>
     * 4. response.page/pageCount/total → PageInfo
     */
    override suspend fun parse(content: String, url: String): ParsingResult {
        android.util.Log.d("CmsJsonParser", "【CMS JSON解析】开始解析，URL: $url")
        try {
            // 步骤1: JSON反序列化
            android.util.Log.d("CmsJsonParser", "【CMS JSON解析】开始JSON反序列化")
            val response = gson.fromJson(content, CmsResponseDto::class.java)
            android.util.Log.i("CmsJsonParser", "【CMS JSON解析】JSON解析成功，视频数量: ${response.videos.size}, 分类数量: ${response.categories.size}, 页码: ${response.page}/${response.pageCount}")
            
            // 步骤2: 转换分类列表
            android.util.Log.d("CmsJsonParser", "【CMS JSON解析】开始转换分类列表，原始分类数量: ${response.categories.size}")
            
            // 输出原始分类数据示例（前5个）
            response.categories.take(5).forEachIndexed { index, category ->
                android.util.Log.d("CmsJsonParser", "【原始分类数据示例 ${index + 1}】typeId: ${category.typeId}, typeName: ${category.typeName}")
            }
            
            val categories = response.categories.map { 
                VideoCategory(
                    id = it.typeId,           // 分类ID
                    name = it.typeName,       // 分类名称
                    url = url,                // 分类URL（使用API地址）
                    description = null
                )
            }
            android.util.Log.i("CmsJsonParser", "【CMS JSON解析】分类转换完成，共 ${categories.size} 个分类")

            // 步骤3: 转换视频列表
            android.util.Log.d("CmsJsonParser", "【CMS JSON解析】开始转换视频列表，原始视频数量: ${response.videos.size}")
            
            // 输出原始视频数据示例（前3个）
            response.videos.take(3).forEachIndexed { index, dto ->
                android.util.Log.d("CmsJsonParser", "【原始视频数据示例 ${index + 1}】vodId: ${dto.vodId}, vodName: ${dto.vodName}, typeId: ${dto.typeId}, typeName: ${dto.typeName}, vodPic: ${dto.vodPic?.take(50) ?: "null"}, vodPlayUrl: ${dto.vodPlayUrl?.take(50) ?: "null"}")
            }
            
            val videos = response.videos.mapIndexed { index, dto ->
                val video = Video(
                    id = dto.vodId,                                    // 视频ID
                    title = dto.vodName,                               // 视频标题
                    url = url,                                         // 详情页URL（这里用API地址代替，实际应该解析详情页URL）
                    thumbnailUrl = dto.vodPic,                         // 缩略图URL
                    duration = null,                                   // 时长（CMS接口通常不提供）
                    description = dto.vodBlurb ?: dto.vodContent,      // 描述（优先使用vodBlurb）
                    category = dto.typeName ?: categories.find { it.id == dto.typeId }?.name,  // 分类名称
                    playUrl = dto.vodPlayUrl,                          // 播放URL（原始播放列表字符串，格式如：线路1$url1#线路2$url2）
                    sourceUrl = url
                )
                // 每处理100个视频输出一次进度
                if ((index + 1) % 100 == 0) {
                    android.util.Log.d("CmsJsonParser", "【CMS JSON解析】视频转换进度: ${index + 1}/${response.videos.size}")
                }
                video
            }
            android.util.Log.i("CmsJsonParser", "【CMS JSON解析】视频转换完成，共 ${videos.size} 个视频")

            // 步骤4: 构建分页信息
            val currentPage = response.page?.toIntOrNull() ?: 1
            val pageInfo = PageInfo(
                currentPage = currentPage,
                totalPages = response.pageCount,
                totalItems = response.total,
                hasNextPage = currentPage < response.pageCount,
                hasPreviousPage = currentPage > 1
            )
            android.util.Log.d("CmsJsonParser", "【CMS JSON解析】分页信息: 当前页 $currentPage/$response.pageCount, 总数: ${response.total}")

            // 输出转换后的视频数据示例（前5个）
            videos.take(5).forEachIndexed { index, video ->
                android.util.Log.i("CmsJsonParser", "【转换后视频数据示例 ${index + 1}】ID: ${video.id}, 标题: ${video.title}, 分类: ${video.category}, 缩略图: ${video.thumbnailUrl?.take(50) ?: "null"}, 播放URL: ${video.playUrl?.take(50) ?: "null"}")
            }
            if (videos.size > 5) {
                android.util.Log.d("CmsJsonParser", "【视频信息】... 还有 ${videos.size - 5} 个视频未显示")
            }

            // 步骤5: 返回内容解析结果
            android.util.Log.i("CmsJsonParser", "【CMS JSON解析】解析完成，返回 ${videos.size} 个视频，${categories.size} 个分类，分页信息: 当前页 $currentPage/$response.pageCount，总数: ${response.total}")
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
            android.util.Log.e("CmsJsonParser", "【CMS JSON解析失败】URL: $url, 错误: ${e.message}", e)
            throw ParseException("【CMS JSON解析失败】JSON格式错误或缺少必需字段", e)
        }
    }
}
