package com.nedhuo.customtv.data.local.dao

import androidx.room.*
import com.nedhuo.customtv.data.local.entity.*
import kotlinx.coroutines.flow.Flow

/**
 * 视频 DAO 接口
 */
@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY createdAt DESC")
    fun getAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE category = :category ORDER BY createdAt DESC")
    fun getVideosByCategory(category: String): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun getVideoById(id: String): VideoEntity?

    @Query("SELECT * FROM videos WHERE url = :url")
    suspend fun getVideoByUrl(url: String): VideoEntity?

    @Query("SELECT * FROM videos WHERE title LIKE '%' || :keyword || '%' ORDER BY createdAt DESC")
    fun searchVideos(keyword: String): Flow<List<VideoEntity>>

    @Query("SELECT DISTINCT category FROM videos WHERE category IS NOT NULL ORDER BY category")
    fun getAllCategories(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<VideoEntity>)

    @Update
    suspend fun updateVideo(video: VideoEntity)

    @Query("UPDATE videos SET playUrl = :playUrl, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePlayUrl(id: String, playUrl: String, updatedAt: Long = System.currentTimeMillis())

    @Delete
    suspend fun deleteVideo(video: VideoEntity)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteVideoById(id: String)

    @Query("DELETE FROM videos")
    suspend fun deleteAllVideos()

    @Query("SELECT COUNT(*) FROM videos")
    suspend fun getVideoCount(): Int

    @Query("DELETE FROM videos WHERE sourceUrl = :sourceUrl")
    suspend fun deleteVideosBySourceUrl(sourceUrl: String)
}

/**
 * 分类 DAO 接口
 */
@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE parentId IS NULL ORDER BY sortOrder ASC")
    fun getRootCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()
}

/**
 * 下载任务 DAO 接口
 */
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

/**
 * 播放历史 DAO 接口
 */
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

/**
 * 视频源 DAO 接口
 */
@Dao
interface VideoSourceDao {
    @Query("SELECT * FROM video_sources ORDER BY priority ASC, name ASC")
    fun getAllSources(): Flow<List<VideoSourceEntity>>

    @Query("SELECT * FROM video_sources WHERE isEnabled = 1 ORDER BY priority ASC, name ASC")
    fun getEnabledSources(): Flow<List<VideoSourceEntity>>

    @Query("SELECT * FROM video_sources WHERE id = :id")
    suspend fun getSourceById(id: String): VideoSourceEntity?

    @Query("SELECT * FROM video_sources WHERE isEnabled = 1 ORDER BY priority ASC LIMIT 1")
    suspend fun getDefaultSource(): VideoSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: VideoSourceEntity)

    @Update
    suspend fun updateSource(source: VideoSourceEntity)

    @Query("UPDATE video_sources SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setSourceEnabled(id: String, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Delete
    suspend fun deleteSource(source: VideoSourceEntity)

    @Query("DELETE FROM video_sources WHERE id = :id")
    suspend fun deleteSourceById(id: String)

    @Query("UPDATE video_sources SET parsingStatus = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateParsingStatus(id: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("""
        UPDATE video_sources
        SET parsingStatus = 'PARSING',
            parseProgressStep = :step,
            parseProgressValue = :progressValue,
            parseProgressCurrent = :currentCount,
            parseProgressTotal = :totalCount,
            updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun updateParsingProgress(
        id: String,
        step: String,
        progressValue: Float,
        currentCount: Int,
        totalCount: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE video_sources SET videoCount = videoCount + :count WHERE id = :id")
    suspend fun incrementVideoCount(id: String, count: Int)

    @Query("""
        UPDATE video_sources
        SET parsingStatus = :status,
            lastParsedAt = :lastParsedAt,
            videoCount = :videoCount,
            parseProgressStep = NULL,
            parseProgressValue = 0,
            parseProgressCurrent = 0,
            parseProgressTotal = 0,
            updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun markParsingSuccess(
        id: String,
        status: String,
        lastParsedAt: Long,
        videoCount: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("""
        UPDATE video_sources
        SET parsingStatus = :status,
            lastErrorMessage = :lastErrorMessage,
            parseProgressStep = NULL,
            parseProgressValue = 0,
            parseProgressCurrent = 0,
            parseProgressTotal = 0,
            updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun markParsingFailed(
        id: String,
        status: String,
        lastErrorMessage: String,
        updatedAt: Long = System.currentTimeMillis()
    )
}
