package com.nedhuo.customtv.data.remote.model

import com.google.gson.annotations.SerializedName

/**
 * TVBox configuration data transfer object
 */
data class TvBoxConfigDto(
    @SerializedName("sites")
    val sites: List<TvBoxSiteDto> = emptyList(),
    
    @SerializedName("spider")
    val spider: String? = null,
    
    @SerializedName("wallpaper")
    val wallpaper: String? = null
)

/**
 * TVBox site configuration
 */
data class TvBoxSiteDto(
    @SerializedName("key")
    val key: String,
    
    @SerializedName("name")
    val name: String,
    
    @SerializedName("type")
    val type: Int, // 0: xml, 1: json, 3: spider
    
    @SerializedName("api")
    val api: String,
    
    @SerializedName("searchable")
    val searchable: Int = 0,
    
    @SerializedName("quickSearch")
    val quickSearch: Int = 0,
    
    @SerializedName("filterable")
    val filterable: Int = 0,
    
    @SerializedName("ext")
    val ext: String? = null,
    
    @SerializedName("jar")
    val jar: String? = null,
    
    @SerializedName("playerType")
    val playerType: Int? = null,
    
    @SerializedName("categories")
    val categories: List<String>? = null
)
