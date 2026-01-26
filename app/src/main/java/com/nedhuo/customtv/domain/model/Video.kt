package com.nedhuo.customtv.domain.model

/**
 * 视频数据模型
 *
 * 【用途说明】
 * - 列表页展示：使用基础字段（id, title, thumbnailUrl, category, remarks）
 * - 详情页展示：使用完整字段（包含 playFrom, playUrl, actor, director 等）
 *
 * @param id 视频唯一标识
 * @param title 视频标题
 * @param url 视频页面 URL
 * @param thumbnailUrl 缩略图 URL
 * @param duration 视频时长（毫秒）
 * @param description 视频描述
 * @param category 视频分类
 * @param playUrl 播放 URL（原始字符串，格式：线路1$url1#线路2$url2$$$...）
 * @param playFrom 播放线路来源（格式：线路1$$$线路2$$$...）
 * @param sourceUrl 源站 URL
 * @param remarks 备注信息（如：更新至第X集、HD高清）
 * @param year 年份
 * @param area 地区
 * @param actor 演员
 * @param director 导演
 * @param score 评分
 * @param createdAt 创建时间戳
 */
data class Video(
    val id: String,
    val title: String,
    val url: String,
    val thumbnailUrl: String?,
    val duration: Long?,
    val description: String?,
    val category: String?,
    val playUrl: String?,
    val playFrom: String? = null,
    val sourceUrl: String,
    val remarks: String? = null,
    val year: String? = null,
    val area: String? = null,
    val actor: String? = null,
    val director: String? = null,
    val score: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    /**
     * 是否有播放URL
     */
    fun hasPlayUrl(): Boolean = !playUrl.isNullOrBlank()

    /**
     * 是否为详情数据（有完整的播放URL）
     */
    fun isDetailLoaded(): Boolean = hasPlayUrl()
}

/**
 * 视频分类数据模型
 * @param id 分类唯一标识
 * @param name 分类名称
 * @param url 分类页面 URL
 * @param description 分类描述
 * @param parentId 父分类 ID
 * @param sortOrder 排序顺序
 */
data class VideoCategory(
    val id: String,
    val name: String,
    val url: String,
    val description: String?,
    val parentId: String? = null,
    val sortOrder: Int = 0
)

/**
 * 解析结果数据模型
 * @param sourceUrl 源站 URL
 * @param videos 视频列表
 * @param categories 分类列表
 * @param isConfig 是否为配置源解析结果
 */
data class ParseResult(
    val sourceUrl: String,
    val videos: List<Video>,
    val categories: List<VideoCategory>,
    val pageInfo: PageInfo?,
    val isConfig: Boolean = false
)

/**
 * 分页信息数据模型
 * @param currentPage 当前页码
 * @param totalPages 总页数
 * @param totalItems 总条目数
 * @param hasNextPage 是否有下一页
 * @param hasPreviousPage 是否有上一页
 */
data class PageInfo(
    val currentPage: Int,
    val totalPages: Int,
    val totalItems: Int,
    val hasNextPage: Boolean,
    val hasPreviousPage: Boolean
)

/**
 * 视频源配置数据模型
 * @param id 视频源唯一标识
 * @param tvBoxSourceId 接口源 ID
 * @param name 视频源名称
 * @param baseUrl 基础 URL
 * @param isEnabled 是否启用
 * @param priority 优先级
 */
data class VideoSource(
    val id: String,
    val tvBoxSourceId: String,
    val name: String,
    val baseUrl: String,
    val isEnabled: Boolean = true,
    val priority: Int = 0,

    val type: Int = 0,
    val api: String? = null,
    val ext: String? = null,
    val jar: String? = null,
    val playerType: Int? = null,
    val searchable: Int = 0,
    val quickSearch: Int = 0,
    val filterable: Int = 0,
    val categories: List<String>? = null
)
