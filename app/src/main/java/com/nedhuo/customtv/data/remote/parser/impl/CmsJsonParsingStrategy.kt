package com.nedhuo.customtv.data.remote.parser.impl

import android.util.Log
import com.google.gson.Gson
import com.nedhuo.customtv.data.remote.ParseException
import com.nedhuo.customtv.data.remote.model.CmsResponseDto
import com.nedhuo.customtv.data.remote.model.CmsVideoDto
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
 * 【支持的接口类型】
 * 1. 视频列表接口: ?ac=videolist&t={分类ID}&pg={页码}
 * 2. 视频详情接口: ?ac=detail&ids={视频ID}
 * 3. 搜索接口: ?ac=videolist&wd={关键词}&pg={页码}
 *
 * 【JSON格式特征】
 * {
 *   "code": 1,           // 状态码（可选）
 *   "class": [...],      // 分类列表（列表接口才有）
 *   "list": [...],       // 视频列表（必需）
 *   "page": 1,           // 当前页码
 *   "pagecount": 10,     // 总页数
 *   "total": 100         // 总记录数
 * }
 *
 * 【数据映射】
 * - class[].typeId → VideoCategory.id
 * - class[].typeName → VideoCategory.name
 * - list[].vodId → Video.id
 * - list[].vodName → Video.title
 * - list[].vodPic → Video.thumbnailUrl
 * - list[].vodPlayFrom → Video.playFrom（播放线路来源）
 * - list[].vodPlayUrl → Video.playUrl（播放URL列表）
 * - list[].vodRemarks → Video.remarks（备注信息）
 * - list[].vodYear → Video.year
 * - list[].vodArea → Video.area
 * - list[].vodActor → Video.actor
 * - list[].vodDirector → Video.director
 * - list[].vodScore → Video.score
 */
@Singleton
class CmsJsonParsingStrategy @Inject constructor() : ParsingStrategy {

    companion object {
        private const val TAG = "CmsJsonParser"
    }

    private val gson = Gson()

    /**
     * 检测内容是否支持CMS JSON格式
     *
     * 【检测规则】
     * 1. 必须是JSON格式（以{开头，以}结尾）
     * 2. 必须包含"list"字段（视频列表）
     * 3. 可以包含"class"字段（分类列表，列表接口）或不包含（详情/搜索接口）
     */
    override fun isSupported(content: String, url: String): Boolean {
        val trimmed = content.trim()
        val isJson = trimmed.startsWith("{") && trimmed.endsWith("}")
        val hasList = trimmed.contains("\"list\"")
        // 放宽检测条件：只要有 list 字段就认为是 CMS 格式
        // 详情接口可能没有 class 字段
        return isJson && hasList
    }

    /**
     * 解析CMS JSON内容
     *
     * 【自动识别接口类型】
     * - 如果响应包含 class 字段且有数据：列表接口
     * - 如果响应 list 中的视频有完整的 vodPlayUrl：详情接口
     * - 其他情况：按列表接口处理
     */
    override suspend fun parse(content: String, url: String): ParsingResult {
        Log.d(TAG, "【CMS JSON解析】开始解析")
        Log.d(TAG, "  URL: $url")
        Log.d(TAG, "  内容长度: ${content.length}")

        try {
            // JSON反序列化
            Log.d(TAG, "【JSON反序列化】开始...")
            val response: CmsResponseDto
            try {
                response = gson.fromJson(content, CmsResponseDto::class.java)
            } catch (e: Exception) {
                Log.e(TAG, "【JSON反序列化失败】")
                Log.e(TAG, "  错误类型: ${e.javaClass.simpleName}")
                Log.e(TAG, "  错误信息: ${e.message}")
                Log.e(TAG, "  内容预览: ${content.take(300)}")

                // 尝试诊断问题
                diagnoseJsonError(content, e)

                throw ParseException("JSON反序列化失败: ${e.message}", e)
            }

            // 检查响应状态
            if (response.code != 0 && response.code != 1 && response.code != 200) {
                Log.w(TAG, "【响应状态】code=${response.code}, msg=${response.msg}")
            }

            Log.i(TAG, "【JSON解析成功】")
            Log.i(TAG, "  code: ${response.code}, msg: ${response.msg ?: "无"}")
            Log.i(TAG, "  视频数量: ${response.videos.size}")
            Log.i(TAG, "  分类数量: ${response.categories.size}")
            Log.i(TAG, "  分页: ${response.page}/${response.pageCount}, 总数: ${response.total}")

            // 检查是否有数据
            if (response.videos.isEmpty() && response.categories.isEmpty()) {
                Log.w(TAG, "【警告】响应数据为空，可能原因：")
                Log.w(TAG, "  1. 接口返回空数据")
                Log.w(TAG, "  2. 参数错误（如分类ID不存在）")
                Log.w(TAG, "  3. 搜索无结果")
            }

            // 转换分类列表
            val categories = parseCategories(response, url)

            // 转换视频列表
            val videos = parseVideos(response, categories, url)

            // 构建分页信息
            val pageInfo = buildPageInfo(response)

            Log.i(TAG, "【解析完成】视频: ${videos.size}, 分类: ${categories.size}")

            return ParsingResult.Content(
                ParseResult(
                    sourceUrl = url,
                    videos = videos,
                    categories = categories,
                    pageInfo = pageInfo,
                    isConfig = false
                )
            )
        } catch (e: ParseException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "【CMS JSON解析失败】")
            Log.e(TAG, "  URL: $url")
            Log.e(TAG, "  错误类型: ${e.javaClass.simpleName}")
            Log.e(TAG, "  错误信息: ${e.message}")
            Log.e(TAG, "  内容预览: ${content.take(300)}")
            Log.e(TAG, "【详细堆栈】", e)
            throw ParseException("CMS JSON解析失败: ${e.message}", e)
        }
    }

    /**
     * 诊断JSON解析错误
     */
    private fun diagnoseJsonError(content: String, error: Exception) {
        val message = error.message ?: ""
        val trimmed = content.trim()

        when {
            !trimmed.startsWith("{") -> {
                Log.e(TAG, "【诊断】内容不是JSON对象，第一个字符: '${trimmed.firstOrNull()}'")
                if (trimmed.startsWith("<!DOCTYPE") || trimmed.startsWith("<html")) {
                    Log.e(TAG, "【诊断】内容是HTML页面，可能原因：")
                    Log.e(TAG, "  1. 站点返回了错误页面")
                    Log.e(TAG, "  2. 站点需要登录验证")
                    Log.e(TAG, "  3. 被反爬虫拦截")
                }
            }
            message.contains("Expected") -> {
                Log.e(TAG, "【诊断】JSON格式错误，期望的类型不匹配")
            }
            message.contains("Unterminated") -> {
                Log.e(TAG, "【诊断】JSON未正确结束，可能被截断")
            }
            message.contains("Malformed") -> {
                Log.e(TAG, "【诊断】JSON格式畸形，包含非法字符")
            }
        }
    }

    /**
     * 解析分类列表
     */
    private fun parseCategories(response: CmsResponseDto, url: String): List<VideoCategory> {
        if (response.categories.isEmpty()) {
            Log.d(TAG, "【CMS JSON解析】没有分类数据（可能是详情/搜索接口）")
            return emptyList()
        }

        Log.d(TAG, "【CMS JSON解析】开始转换分类列表，原始分类数量: ${response.categories.size}")

        return response.categories.mapIndexed { index, category ->
            VideoCategory(
                id = category.typeId,
                name = category.typeName,
                url = url,
                description = null,
                parentId = category.typePid,
                sortOrder = category.typeSort ?: index
            )
        }.also {
            Log.i(TAG, "【CMS JSON解析】分类转换完成，共 ${it.size} 个分类")
        }
    }

    /**
     * 解析视频列表
     */
    private fun parseVideos(
        response: CmsResponseDto,
        categories: List<VideoCategory>,
        url: String
    ): List<Video> {
        if (response.videos.isEmpty()) {
            Log.d(TAG, "【CMS JSON解析】没有视频数据")
            return emptyList()
        }

        Log.d(TAG, "【CMS JSON解析】开始转换视频列表，原始视频数量: ${response.videos.size}")

        // 输出原始视频数据示例（前3个）
        response.videos.take(3).forEachIndexed { index, dto ->
            Log.d(
                TAG,
                "【原始视频数据示例 ${index + 1}】vodId: ${dto.vodId}, vodName: ${dto.vodName}, " +
                    "typeId: ${dto.typeId}, vodRemarks: ${dto.vodRemarks}, " +
                    "hasPlayUrl: ${dto.hasPlayUrl()}"
            )
        }

        return response.videos.mapIndexed { index, dto ->
            convertToVideo(dto, categories, url).also {
                if ((index + 1) % 100 == 0) {
                    Log.d(TAG, "【CMS JSON解析】视频转换进度: ${index + 1}/${response.videos.size}")
                }
            }
        }.also {
            Log.i(TAG, "【CMS JSON解析】视频转换完成，共 ${it.size} 个视频")

            // 输出转换后的视频数据示例（前3个）
            it.take(3).forEachIndexed { index, video ->
                Log.i(
                    TAG,
                    "【转换后视频数据示例 ${index + 1}】ID: ${video.id}, 标题: ${video.title}, " +
                        "分类: ${video.category}, 备注: ${video.remarks}, " +
                        "hasPlayUrl: ${video.hasPlayUrl()}"
                )
            }
        }
    }

    /**
     * 将 CmsVideoDto 转换为 Video 领域模型
     */
    private fun convertToVideo(
        dto: CmsVideoDto,
        categories: List<VideoCategory>,
        url: String
    ): Video {
        // 获取分类名称（优先使用 typeName，其次从分类列表中查找）
        val categoryName = dto.typeName
            ?: categories.find { it.id == dto.typeId }?.name

        return Video(
            id = dto.vodId,
            title = dto.vodName,
            url = url,
            thumbnailUrl = dto.vodPic,
            duration = null,
            description = dto.getDescription(),
            category = categoryName,
            playUrl = dto.vodPlayUrl,
            playFrom = dto.vodPlayFrom,
            sourceUrl = url,
            remarks = dto.vodRemarks,
            year = dto.vodYear,
            area = dto.vodArea,
            actor = dto.vodActor,
            director = dto.vodDirector,
            score = dto.vodScore ?: dto.vodDoubanScore
        )
    }

    /**
     * 构建分页信息
     */
    private fun buildPageInfo(response: CmsResponseDto): PageInfo {
        val currentPage = response.page?.toIntOrNull() ?: 1
        return PageInfo(
            currentPage = currentPage,
            totalPages = response.pageCount,
            totalItems = response.total,
            hasNextPage = currentPage < response.pageCount,
            hasPreviousPage = currentPage > 1
        ).also {
            Log.d(TAG, "【CMS JSON解析】分页信息: 当前页 $currentPage/${response.pageCount}, 总数: ${response.total}")
        }
    }
}
