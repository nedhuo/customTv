package com.nedhuo.customtv.data.remote.model

import com.google.gson.annotations.SerializedName

/**
 * CMS 接口响应 DTO (Type 1 JSON)
 *
 * 【适用接口】
 * - 视频列表接口: ?ac=videolist
 * - 视频详情接口: ?ac=detail
 * - 搜索接口: ?ac=videolist&wd=关键词
 *
 * 【响应格式说明】
 * 列表接口和详情接口返回相同的结构，区别在于：
 * - 列表接口: list 中的视频信息较简略，可能没有完整的播放URL
 * - 详情接口: list 中的视频信息完整，包含所有字段
 */
data class CmsResponseDto(
    @SerializedName("code")
    val code: Int = 0,

    @SerializedName("msg")
    val msg: String? = null,

    @SerializedName("page")
    val page: String? = null,

    @SerializedName("pagecount")
    val pageCount: Int = 0,

    @SerializedName("limit")
    val limit: String? = null,

    @SerializedName("total")
    val total: Int = 0,

    @SerializedName("class")
    val categories: List<CmsCategoryDto> = emptyList(),

    @SerializedName("list")
    val videos: List<CmsVideoDto> = emptyList()
) {
    /**
     * 判断是否为有效响应
     */
    fun isValid(): Boolean = code == 1 || videos.isNotEmpty()

    /**
     * 判断是否有更多数据
     */
    fun hasMore(): Boolean {
        val currentPage = page?.toIntOrNull() ?: 1
        return currentPage < pageCount
    }
}

/**
 * CMS 分类数据 DTO
 */
data class CmsCategoryDto(
    @SerializedName("type_id")
    val typeId: String,

    @SerializedName("type_name")
    val typeName: String,

    @SerializedName("type_pid")
    val typePid: String? = null,

    @SerializedName("type_sort")
    val typeSort: Int? = null
)

/**
 * CMS 视频数据 DTO
 *
 * 【字段说明】
 * - vodId: 视频唯一标识
 * - vodName: 视频名称/标题
 * - vodPic: 封面图URL
 * - vodRemarks: 备注信息（如：更新至第X集、HD高清等）
 * - vodPlayFrom: 播放线路来源（多线路用$$$分隔）
 * - vodPlayUrl: 播放URL列表（多线路用$$$分隔，每线路内剧集用#分隔，名称和URL用$分隔）
 *
 * 【播放URL格式示例】
 * vodPlayFrom: "线路1$$$线路2"
 * vodPlayUrl: "第01集$url1#第02集$url2$$$第01集$url3#第02集$url4"
 */
data class CmsVideoDto(
    @SerializedName("vod_id")
    val vodId: String,

    @SerializedName("vod_name")
    val vodName: String,

    @SerializedName("type_id")
    val typeId: String,

    @SerializedName("type_name")
    val typeName: String? = null,

    @SerializedName("vod_pic")
    val vodPic: String? = null,

    @SerializedName("vod_remarks")
    val vodRemarks: String? = null,

    @SerializedName("vod_play_from")
    val vodPlayFrom: String? = null,

    @SerializedName("vod_play_url")
    val vodPlayUrl: String? = null,

    @SerializedName("vod_content")
    val vodContent: String? = null,

    @SerializedName("vod_blurb")
    val vodBlurb: String? = null,

    @SerializedName("vod_year")
    val vodYear: String? = null,

    @SerializedName("vod_area")
    val vodArea: String? = null,

    @SerializedName("vod_actor")
    val vodActor: String? = null,

    @SerializedName("vod_director")
    val vodDirector: String? = null,

    @SerializedName("vod_lang")
    val vodLang: String? = null,

    @SerializedName("vod_time")
    val vodTime: String? = null,

    @SerializedName("vod_score")
    val vodScore: String? = null,

    @SerializedName("vod_tag")
    val vodTag: String? = null,

    @SerializedName("vod_class")
    val vodClass: String? = null,

    @SerializedName("vod_douban_id")
    val vodDoubanId: String? = null,

    @SerializedName("vod_douban_score")
    val vodDoubanScore: String? = null
) {
    /**
     * 是否有播放URL
     */
    fun hasPlayUrl(): Boolean = !vodPlayUrl.isNullOrBlank()

    /**
     * 获取简介（优先使用 blurb，其次使用 content 的截取）
     */
    fun getDescription(): String? {
        return vodBlurb?.takeIf { it.isNotBlank() }
            ?: vodContent?.takeIf { it.isNotBlank() }
                ?.replace(Regex("<[^>]*>"), "")
                ?.take(500)
    }
}
