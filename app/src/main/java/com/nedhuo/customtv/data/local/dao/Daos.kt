package com.nedhuo.customtv.data.local.dao

import androidx.room.*
import com.nedhuo.customtv.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos WHERE tvBoxSourceId = :tvBoxSourceId AND siteId = :siteId ORDER BY createdAt DESC")
    fun getVideosBySite(tvBoxSourceId: String, siteId: String): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE tvBoxSourceId = :tvBoxSourceId AND siteId = :siteId AND category = :category ORDER BY createdAt DESC")
    fun getVideosByCategory(tvBoxSourceId: String, siteId: String, category: String): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun getVideoById(id: String): VideoEntity?

    @Query("SELECT * FROM videos WHERE url = :url")
    suspend fun getVideoByUrl(url: String): VideoEntity?

    @Query("SELECT * FROM videos WHERE title LIKE '%' || :keyword || '%' ORDER BY createdAt DESC")
    fun searchVideos(keyword: String): Flow<List<VideoEntity>>

    @Query("SELECT DISTINCT category FROM videos WHERE tvBoxSourceId = :tvBoxSourceId AND siteId = :siteId AND category IS NOT NULL ORDER BY category")
    fun getAllCategories(tvBoxSourceId: String, siteId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<VideoEntity>)

    /**
     * 使用事务批量保存视频
     * 删除旧数据 + 插入新数据作为一个原子操作，只触发一次 Flow 更新
     * 避免批量插入时频繁触发 UI 刷新导致闪烁
     */
    @Transaction
    suspend fun replaceVideosForSite(
        tvBoxSourceId: String,
        siteId: String,
        videos: List<VideoEntity>
    ) {
        deleteVideosBySite(tvBoxSourceId, siteId)
        insertVideos(videos)
    }

    @Update
    suspend fun updateVideo(video: VideoEntity)

    @Query("UPDATE videos SET playUrl = :playUrl, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePlayUrl(id: String, playUrl: String, updatedAt: Long = System.currentTimeMillis())

    @Delete
    suspend fun deleteVideo(video: VideoEntity)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteVideoById(id: String)

    @Query("SELECT COUNT(*) FROM videos")
    suspend fun getVideoCount(): Int

    @Query("DELETE FROM videos WHERE tvBoxSourceId = :tvBoxSourceId AND siteId = :siteId")
    suspend fun deleteVideosBySite(tvBoxSourceId: String, siteId: String)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun getAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = :status ORDER BY createdAt DESC")
    fun getDownloadsByStatus(status: String): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getDownloadById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE videoId = :videoId")
    suspend fun getDownloadByVideoId(videoId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getCompletedDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT COUNT(*) FROM downloads WHERE status = 'COMPLETED'")
    suspend fun getCompletedDownloadsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity)

    @Update
    suspend fun updateDownload(download: DownloadEntity)

    @Query("UPDATE downloads SET progress = :progress, downloadedSize = :downloadedSize WHERE id = :id")
    suspend fun updateProgress(id: String, progress: Int, downloadedSize: Long)

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, errorMessage: String? = null)

    @Query("UPDATE downloads SET status = 'COMPLETED', progress = 100, filePath = :filePath, completedAt = :completedAt WHERE id = :id")
    suspend fun markCompleted(id: String, filePath: String, completedAt: Long = System.currentTimeMillis())

    @Delete
    suspend fun deleteDownload(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownloadById(id: String)

    @Query("DELETE FROM downloads")
    suspend fun deleteAllDownloads()
}

@Dao
interface PlaybackHistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC")
    fun getAllHistory(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun getRecentHistory(limit: Int): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history WHERE videoId = :videoId")
    suspend fun getHistoryByVideoId(videoId: String): PlaybackHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: PlaybackHistoryEntity)

    @Update
    suspend fun updateHistory(history: PlaybackHistoryEntity)

    @Query("UPDATE playback_history SET progress = :progress, lastPlayedAt = :lastPlayedAt WHERE videoId = :videoId")
    suspend fun updateProgress(videoId: String, progress: Long, lastPlayedAt: Long = System.currentTimeMillis())

    @Delete
    suspend fun deleteHistory(history: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history WHERE id = :id")
    suspend fun deleteHistoryById(id: String)

    @Query("DELETE FROM playback_history")
    suspend fun deleteAllHistory()

    @Query("SELECT COUNT(*) FROM playback_history")
    suspend fun getHistoryCount(): Int
}

@Dao
interface TvBoxSourceDao {
    @Query("SELECT * FROM tvbox_sources ORDER BY updatedAt DESC")
    fun getAllSources(): Flow<List<TvBoxSourceEntity>>

    @Query("SELECT * FROM tvbox_sources WHERE isCurrent = 1 LIMIT 1")
    fun getCurrentSource(): Flow<TvBoxSourceEntity?>

    @Query("SELECT * FROM tvbox_sources WHERE isCurrent = 1 LIMIT 1")
    suspend fun getCurrentSourceSync(): TvBoxSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: TvBoxSourceEntity)

    @Query("UPDATE tvbox_sources SET isCurrent = 0 WHERE id != :id")
    suspend fun clearOtherCurrent(id: String)

    @Query("UPDATE tvbox_sources SET isCurrent = 1 WHERE id = :id")
    suspend fun setCurrent(id: String)

    @Query("UPDATE tvbox_sources SET currentSiteId = :siteId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCurrentSiteId(id: String, siteId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE tvbox_sources SET spider = :spider, wallpaper = :wallpaper, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateConfigFields(id: String, spider: String?, wallpaper: String?, updatedAt: Long = System.currentTimeMillis())
    
    /**
     * 删除指定的TvBoxSource
     */
    @Query("DELETE FROM tvbox_sources WHERE id = :id")
    suspend fun deleteSourceById(id: String)
    
    /**
     * 清理垃圾TvBoxSource数据
     * 删除id为"default"且configUrl为空或无效的垃圾数据
     */
    @Query("DELETE FROM tvbox_sources WHERE id = 'default' AND (configUrl IS NULL OR configUrl = '')")
    suspend fun cleanupInvalidTvBoxSources()
}

@Dao
interface SiteDao {
    @Query("SELECT * FROM sites ORDER BY tvBoxSourceId, priority ASC, name ASC")
    fun getAllSitesAllSources(): Flow<List<SiteEntity>>

    @Query("SELECT * FROM sites WHERE tvBoxSourceId = :tvBoxSourceId ORDER BY priority ASC, name ASC")
    fun getAllSites(tvBoxSourceId: String): Flow<List<SiteEntity>>

    @Query("SELECT * FROM sites WHERE tvBoxSourceId = :tvBoxSourceId AND isEnabled = 1 ORDER BY priority ASC, name ASC")
    fun getEnabledSites(tvBoxSourceId: String): Flow<List<SiteEntity>>

    @Query("SELECT * FROM sites WHERE id = :id")
    suspend fun getSiteById(id: String): SiteEntity?

    @Query("SELECT * FROM sites WHERE id = :id")
    fun getSiteByIdFlow(id: String): Flow<SiteEntity?>

    @Query("SELECT * FROM sites WHERE tvBoxSourceId = :tvBoxSourceId AND isEnabled = 1 ORDER BY priority ASC LIMIT 1")
    suspend fun getDefaultSite(tvBoxSourceId: String): SiteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSite(site: SiteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSites(sites: List<SiteEntity>)

    @Query("DELETE FROM sites WHERE tvBoxSourceId = :tvBoxSourceId")
    suspend fun deleteSitesBySource(tvBoxSourceId: String)

    @Query("UPDATE sites SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setSiteEnabled(id: String, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM sites WHERE id = :id")
    suspend fun deleteSiteById(id: String)
    
    /**
     * 清理垃圾站点数据
     * 删除id为"meowtv_default"或"default_site"的测试数据
     */
    @Query("DELETE FROM sites WHERE id IN ('meowtv_default', 'default_site')")
    suspend fun cleanupInvalidSites()
}
