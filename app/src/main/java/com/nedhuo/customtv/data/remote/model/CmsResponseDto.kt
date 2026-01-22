package com.nedhuo.customtv.data.remote.model

import com.google.gson.annotations.SerializedName

/**
 * CMS 接口响应 DTO (Type 1 JSON)
 */
data class CmsResponseDto(
    @SerializedName("code")
    val code: Int = 0,
    
    @SerializedName("msg")
    val msg: String? = null,
    
    @SerializedName("page")
    val page: String? = null, // 有些接口返回 string
    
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
)

data class CmsCategoryDto(
    @SerializedName("type_id")
    val typeId: String, // ID 可能是数字或字符串
    
    @SerializedName("type_name")
    val typeName: String
)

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
    val vodDirector: String? = null
)
