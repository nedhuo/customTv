package com.nedhuo.customtv.data.local.mapper

import com.nedhuo.customtv.data.local.entity.*
import com.nedhuo.customtv.domain.model.*

object VideoMapper {
    fun VideoEntity.toDomain(): Video = Video(
        id = id,
        title = title,
        url = url,
        thumbnailUrl = thumbnailUrl,
        duration = duration,
        description = description,
        category = category,
        playUrl = playUrl,
        playFrom = playFrom,
        sourceUrl = "",
        remarks = remarks,
        year = year,
        area = area,
        actor = actor,
        director = director,
        score = score,
        createdAt = createdAt
    )

    fun Video.toEntity(tvBoxSourceId: String, siteId: String): VideoEntity = VideoEntity(
        id = buildVideoPrimaryId(tvBoxSourceId, siteId, id),
        tvBoxSourceId = tvBoxSourceId,
        siteId = siteId,
        title = title,
        url = url,
        thumbnailUrl = thumbnailUrl,
        duration = duration,
        description = description,
        category = category,
        playUrl = playUrl,
        playFrom = playFrom,
        remarks = remarks,
        year = year,
        area = area,
        actor = actor,
        director = director,
        score = score,
        createdAt = createdAt,
        updatedAt = System.currentTimeMillis()
    )

    fun List<VideoEntity>.toDomainList(): List<Video> = map { it.toDomain() }

    private fun buildVideoPrimaryId(tvBoxSourceId: String, siteId: String, videoId: String): String {
        return "$tvBoxSourceId:$siteId:$videoId"
    }
}

object SiteMapper {
    fun SiteEntity.toDomain(): VideoSource = VideoSource(
        id = id,
        tvBoxSourceId = tvBoxSourceId,
        name = name,
        baseUrl = baseUrl,
        isEnabled = isEnabled,
        priority = priority,
        type = type,
        api = api,
        ext = ext,
        jar = jar,
        playerType = playerType,
        searchable = searchable,
        quickSearch = quickSearch,
        filterable = filterable,
        categories = categories
    )

    fun VideoSource.toEntity(createdAt: Long = System.currentTimeMillis(), updatedAt: Long = System.currentTimeMillis()): SiteEntity = SiteEntity(
        id = id,
        tvBoxSourceId = tvBoxSourceId,
        name = name,
        baseUrl = baseUrl,
        isEnabled = isEnabled,
        priority = priority,
        type = type,
        api = api,
        ext = ext,
        jar = jar,
        playerType = playerType,
        searchable = searchable,
        quickSearch = quickSearch,
        filterable = filterable,
        categories = categories,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    fun List<SiteEntity>.toDomainList(): List<VideoSource> = map { it.toDomain() }
}
