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
import kotlinx.coroutines.flow.firstOrNull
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
        private const val LOCAL_TVBOX_SOURCE_ID = "local_sites"
        private const val LOCAL_TVBOX_SOURCE_URL = "local://sites"
    }

    override fun getAllSources(): Flow<List<VideoSource>> =
        siteDao.getAllSitesAllSources().map { it.toDomainList() }

    override fun getEnabledSources(): Flow<List<VideoSource>> {
        return siteDao.getAllSitesAllSources().map { sites ->
            sites.filter { it.isEnabled }.toDomainList()
        }
    }

    override suspend fun getSourceById(id: String): VideoSource? =
        siteDao.getSiteById(id)?.toDomain()

    override suspend fun getDefaultSource(): VideoSource? {
        Log.d(TAG, "【获取默认站点】开始获取默认站点")
        val site = siteDao.getAllSitesAllSources()
            .map { sites -> sites.firstOrNull { it.isEnabled } ?: sites.firstOrNull() }
            .firstOrNull()
            ?.toDomain()
        if (site != null) {
            Log.d(TAG, "【获取默认站点】找到默认站点: ${site.name}, ID: ${site.id}")
        } else {
            Log.w(TAG, "【获取默认站点】未找到默认站点")
        }
        return site
    }

    override suspend fun addSource(source: VideoSource) {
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
                Log.d(TAG, "【获取当前站点】没有TvBoxSource，直接从站点表获取")
                return@flatMapLatest siteDao.getAllSitesAllSources().map { sites ->
                    val site = sites.firstOrNull { it.isEnabled } ?: sites.firstOrNull()
                    site?.toDomain()
                }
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
        Log.i(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.i(TAG, "【更新当前站点】开始更新")
        Log.i(TAG, "  新站点ID: $id")
        
        try {
            val currentTvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
            Log.d(TAG, "【更新当前站点】当前TvBoxSource: ${currentTvBoxSource?.id ?: "null"}")
            Log.d(TAG, "  名称: ${currentTvBoxSource?.name ?: "无"}")
            Log.d(TAG, "  配置URL: ${currentTvBoxSource?.configUrl ?: "无"}")
            Log.d(TAG, "  当前站点ID: ${currentTvBoxSource?.currentSiteId ?: "无"}")
            
            val tvBoxSourceId = if (currentTvBoxSource == null) {
                Log.w(TAG, "【更新当前站点】当前没有TvBoxSource，创建本地占位源")
                ensureLocalTvBoxSourceExists()
                LOCAL_TVBOX_SOURCE_ID
            } else {
                currentTvBoxSource.id
            }
            
            Log.d(TAG, "【更新当前站点】执行更新...")
            Log.d(TAG, "  TvBoxSource ID: $tvBoxSourceId")
            Log.d(TAG, "  新站点ID: $id")
            
            tvBoxSourceDao.updateCurrentSiteId(tvBoxSourceId, id)
            
            // 验证更新结果
            val updatedTvBoxSource = tvBoxSourceDao.getCurrentSourceSync()
            Log.i(TAG, "【更新当前站点】更新完成")
            Log.i(TAG, "  更新后的站点ID: ${updatedTvBoxSource?.currentSiteId}")
            Log.i(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        } catch (e: Exception) {
            Log.e(TAG, "【更新当前站点】更新失败!")
            Log.e(TAG, "  错误类型: ${e.javaClass.simpleName}")
            Log.e(TAG, "  错误信息: ${e.message}")
            Log.e(TAG, "【详细堆栈】", e)
            throw e
        }
    }

    override fun getEnabledSitesForCurrentTvBoxSource(): Flow<List<VideoSource>> {
        return tvBoxSourceDao.getCurrentSource().flatMapLatest { tvBoxSource ->
            if (tvBoxSource == null) {
                Log.d(TAG, "【获取当前配置源下的启用站点】没有当前配置源，返回空列表")
                return@flatMapLatest flowOf(emptyList())
            }
            Log.d(TAG, "【获取当前配置源下的启用站点】配置源ID: ${tvBoxSource.id}")
            siteDao.getEnabledSites(tvBoxSource.id).map { sites ->
                val enabledSites = sites.toDomainList()
                Log.d(TAG, "【获取当前配置源下的启用站点】找到 ${enabledSites.size} 个启用站点")
                enabledSites
            }
        }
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

    private suspend fun ensureLocalTvBoxSourceExists() {
        val newSource = TvBoxSourceEntity(
            id = LOCAL_TVBOX_SOURCE_ID,
            name = "本地站点",
            configUrl = LOCAL_TVBOX_SOURCE_URL,
            spider = null,
            wallpaper = null,
            currentSiteId = null,
            isCurrent = true
        )
        tvBoxSourceDao.insertSource(newSource)
        tvBoxSourceDao.clearOtherCurrent(LOCAL_TVBOX_SOURCE_ID)
        tvBoxSourceDao.setCurrent(LOCAL_TVBOX_SOURCE_ID)
        Log.i(TAG, "【更新当前站点】已创建本地占位源: $LOCAL_TVBOX_SOURCE_ID")
    }
}
