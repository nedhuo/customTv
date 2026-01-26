package com.nedhuo.customtv.data.repository

import android.util.Log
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

    companion object {
        private const val TAG = "VideoSourceRepository"
    }

    override fun getAllSources(): Flow<List<VideoSource>> =
        siteDao.getAllSitesAllSources().map { it.toDomainList() }

    override fun getEnabledSources(): Flow<List<VideoSource>> {
        return tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            if (tvBoxSource == null) return@flatMapLatest flowOf(emptyList())
            siteDao.getEnabledSites(tvBoxSource.id).map { it.toDomainList() }
        }
    }

    override suspend fun getSourceById(id: String): VideoSource? =
        siteDao.getSiteById(id)?.toDomain()

    override suspend fun getDefaultSource(): VideoSource? {
        Log.d(TAG, "【获取默认站点】开始获取默认站点")
        val tvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
        if (tvBoxSource == null) {
            Log.w(TAG, "【获取默认站点】当前没有TvBoxSource")
            return null
        }
        Log.d(TAG, "【获取默认站点】TvBoxSource ID: ${tvBoxSource.id}, currentSiteId: ${tvBoxSource.currentSiteId}")
        val site = siteDao.getDefaultSite(tvBoxSource.id)?.toDomain()
        if (site != null) {
            Log.d(TAG, "【获取默认站点】找到默认站点: ${site.name}, ID: ${site.id}")
        } else {
            Log.w(TAG, "【获取默认站点】未找到默认站点")
        }
        return site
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
            if (tvBoxSource == null) {
                Log.d(TAG, "【获取当前站点】当前没有TvBoxSource")
                return@flatMapLatest flowOf(null)
            }
            val currentSiteId = tvBoxSource.currentSiteId
            if (currentSiteId.isNullOrBlank()) {
                Log.d(TAG, "【获取当前站点】TvBoxSource存在但currentSiteId为空")
                return@flatMapLatest flowOf(null)
            }
            Log.d(TAG, "【获取当前站点】TvBoxSource ID: ${tvBoxSource.id}, 站点ID: $currentSiteId")
            siteDao.getSiteByIdFlow(currentSiteId).map { siteEntity ->
                val site = siteEntity?.toDomain()
                if (site != null) {
                    Log.d(TAG, "【获取当前站点】找到站点: ${site.name}, ID: ${site.id}")
                } else {
                    Log.w(TAG, "【获取当前站点】站点实体为null")
                }
                site
            }
        }
    }

    override suspend fun updateCurrentSource(id: String) {
        Log.i(TAG, "【更新当前站点】开始更新当前站点ID: $id")
        val currentSource = tvBoxSourceDao.getCurrentSourceSync()
        if (currentSource == null) {
            // 如果没有当前TvBoxSource，不应该创建垃圾数据
            // 应该先初始化TvBoxSource（通过解析配置源）
            Log.e(TAG, "【更新当前站点】错误：没有可用的TvBox配置源")
            throw IllegalStateException("没有可用的TvBox配置源，请先添加配置源")
        }
        val tvBoxSourceId = currentSource.id
        Log.d(TAG, "【更新当前站点】TvBoxSource ID: $tvBoxSourceId, 新站点ID: $id")
        tvBoxSourceDao.updateCurrentSiteId(tvBoxSourceId, id)
        Log.i(TAG, "【更新当前站点】更新完成")
    }

    override suspend fun updateTvBoxConfig(spider: String?, wallpaper: String?, jsonConfigUrl: String?) {
        if (jsonConfigUrl.isNullOrBlank()) {
            // 如果jsonConfigUrl为空，不应该创建垃圾数据
            throw IllegalArgumentException("配置源URL不能为空")
        }
        val sourceId = jsonConfigUrl
        ensureCurrentTvBoxSourceExists(sourceId)
        tvBoxSourceDao.clearOtherCurrent(sourceId)
        tvBoxSourceDao.setCurrent(sourceId)
        tvBoxSourceDao.updateConfigFields(sourceId, spider, wallpaper)
    }

    override suspend fun cleanupInvalidData() {

    }

    private suspend fun ensureCurrentTvBoxSourceExists(sourceId: String) {
        val current = tvBoxSourceDao.getCurrentSourceSync()
        if (current?.id == sourceId) return

        // 如果sourceId是"default"且configUrl为空，不应该创建垃圾数据
        // 只有在解析配置源时才会创建TvBoxSource，此时sourceId应该是配置源URL
        if (sourceId == "default") {
            throw IllegalStateException("不能创建id为'default'的TvBoxSource，请先解析配置源")
        }

        // 只有在解析配置源时才会调用此方法，此时sourceId应该是有效的配置源URL
        val newSource = TvBoxSourceEntity(
            id = sourceId,
            name = "接口源",
            configUrl = sourceId, // configUrl应该是有效的URL，不能为空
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
