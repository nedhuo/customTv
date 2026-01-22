package com.nedhuo.customtv.data.repository

import com.nedhuo.customtv.data.local.dao.SiteDao
import com.nedhuo.customtv.data.local.dao.TvBoxSourceDao
import com.nedhuo.customtv.data.local.entity.TvBoxSourceEntity
import com.nedhuo.customtv.data.local.mapper.SiteMapper.toDomain
import com.nedhuo.customtv.data.local.mapper.SiteMapper.toDomainList
import com.nedhuo.customtv.data.local.mapper.SiteMapper.toEntity
import com.nedhuo.customtv.domain.model.VideoSource
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 视频源仓储实现
 */
@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class VideoSourceRepositoryImpl @Inject constructor(
    private val tvBoxSourceDao: TvBoxSourceDao,
    private val siteDao: SiteDao
) : VideoSourceRepository {

    override fun getAllSources(): Flow<List<VideoSource>> {
        return tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            if (tvBoxSource == null) return@flatMapLatest flowOf(emptyList())
            siteDao.getAllSites(tvBoxSource.id).map { it.toDomainList() }
        }
    }

    override fun getEnabledSources(): Flow<List<VideoSource>> {
        return tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            if (tvBoxSource == null) return@flatMapLatest flowOf(emptyList())
            siteDao.getEnabledSites(tvBoxSource.id).map { it.toDomainList() }
        }
    }

    override suspend fun getSourceById(id: String): VideoSource? =
        siteDao.getSiteById(id)?.toDomain()

    override suspend fun getDefaultSource(): VideoSource? =
        tvBoxSourceDao.getCurrentSourceSync()?.let { tvBoxSource ->
            siteDao.getDefaultSite(tvBoxSource.id)?.toDomain()
        }

    override suspend fun addSource(source: VideoSource) {
        ensureCurrentTvBoxSourceExists(source.tvBoxSourceId)
        siteDao.insertSite(source.toEntity())
    }

    override suspend fun updateSource(source: VideoSource) {
        siteDao.insertSite(source.toEntity())
    }

    override suspend fun deleteSource(id: String) {
        siteDao.deleteSiteById(id)
    }

    override suspend fun setSourceEnabled(id: String, enabled: Boolean) {
        siteDao.setSiteEnabled(id, enabled)
    }

    override suspend fun hasSources(): Boolean {
        return getAllSources().map { it.isNotEmpty() }.let { flow ->
            var result = false
            flow.collect { result = it; return@collect }
            result
        }
    }

    override fun getCurrentSource(): Flow<VideoSource?> {
        return tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            val currentSiteId = tvBoxSource?.currentSiteId
            if (tvBoxSource == null || currentSiteId.isNullOrBlank()) return@flatMapLatest flowOf(null)
            siteDao.getSiteByIdFlow(currentSiteId).map { it?.toDomain() }
        }
    }
    
    override suspend fun updateCurrentSource(id: String) {
        val currentSource = tvBoxSourceDao.getCurrentSourceSync()
        val tvBoxSourceId = currentSource?.id ?: "default"
        ensureCurrentTvBoxSourceExists(tvBoxSourceId)
        tvBoxSourceDao.updateCurrentSiteId(tvBoxSourceId, id)
    }

    override suspend fun updateTvBoxConfig(spider: String?, wallpaper: String?, jsonConfigUrl: String?) {
        val sourceId = jsonConfigUrl ?: "default"
        ensureCurrentTvBoxSourceExists(sourceId)
        tvBoxSourceDao.clearOtherCurrent(sourceId)
        tvBoxSourceDao.setCurrent(sourceId)
        tvBoxSourceDao.updateConfigFields(sourceId, spider, wallpaper)
    }

    private suspend fun ensureCurrentTvBoxSourceExists(sourceId: String) {
        val current = tvBoxSourceDao.getCurrentSourceSync()
        if (current?.id == sourceId) return
        val newSource = TvBoxSourceEntity(
            id = sourceId,
            name = "默认接口源",
            configUrl = if (sourceId == "default") "" else sourceId,
            spider = null,
            wallpaper = null,
            currentSiteId = null,
            isCurrent = true
        )
        tvBoxSourceDao.insertSource(newSource)
        tvBoxSourceDao.clearOtherCurrent(sourceId)
        tvBoxSourceDao.setCurrent(sourceId)
    }
}
