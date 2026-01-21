package com.nedhuo.customtv.data.repository

import com.nedhuo.customtv.data.local.dao.VideoSourceDao
import com.nedhuo.customtv.data.local.mapper.VideoSourceMapper.toDomain
import com.nedhuo.customtv.data.local.mapper.VideoSourceMapper.toDomainList
import com.nedhuo.customtv.data.local.mapper.VideoSourceMapper.toEntity
import com.nedhuo.customtv.domain.constant.Constants
import com.nedhuo.customtv.domain.model.ParseProgress
import com.nedhuo.customtv.domain.model.ParsingStatus
import com.nedhuo.customtv.domain.model.VideoSource
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 视频源仓储实现
 */
@Singleton
class VideoSourceRepositoryImpl @Inject constructor(
    private val videoSourceDao: VideoSourceDao
) : VideoSourceRepository {

    override fun getAllSources(): Flow<List<VideoSource>> =
        videoSourceDao.getAllSources().map { it.toDomainList() }

    override fun getEnabledSources(): Flow<List<VideoSource>> =
        videoSourceDao.getEnabledSources().map { it.toDomainList() }

    override suspend fun getSourceById(id: String): VideoSource? =
        videoSourceDao.getSourceById(id)?.toDomain()

    override suspend fun getDefaultSource(): VideoSource? =
        videoSourceDao.getDefaultSource()?.toDomain()

    override suspend fun addSource(source: VideoSource) {
        videoSourceDao.insertSource(source.toEntity())
    }

    override suspend fun updateSource(source: VideoSource) {
        videoSourceDao.updateSource(source.toEntity())
    }

    override suspend fun deleteSource(id: String) {
        videoSourceDao.deleteSourceById(id)
    }

    override suspend fun setSourceEnabled(id: String, enabled: Boolean) {
        videoSourceDao.setSourceEnabled(id, enabled)
    }

    override suspend fun hasSources(): Boolean {
        return videoSourceDao.getAllSources().map { it.isNotEmpty() }.let { flow ->
            var result = false
            flow.collect { result = it; return@collect }
            result
        }
    }

    override suspend fun updateParsingStatus(id: String, status: ParsingStatus) {
        videoSourceDao.updateParsingStatus(id, status.name)
    }

    override suspend fun updateParsingProgress(id: String, progress: ParseProgress) {
        videoSourceDao.updateParsingProgress(
            id = id,
            step = progress.currentStep,
            progressValue = progress.progress,
            currentCount = progress.currentCount,
            totalCount = progress.totalCount
        )
    }

    override suspend fun incrementVideoCount(id: String, count: Int = 1) {
        videoSourceDao.incrementVideoCount(id, count)
    }

    override suspend fun markParsingSuccess(id: String, videoCount: Int) {
        val currentTime = System.currentTimeMillis()
        videoSourceDao.markParsingSuccess(
            id = id,
            status = ParsingStatus.SUCCESS.name,
            lastParsedAt = currentTime,
            videoCount = videoCount,
            updatedAt = currentTime
        )
    }

    override suspend fun markParsingFailed(id: String, errorMessage: String) {
        val currentTime = System.currentTimeMillis()
        videoSourceDao.markParsingFailed(
            id = id,
            status = ParsingStatus.FAILED.name,
            lastErrorMessage = errorMessage,
            updatedAt = currentTime
        )
    }
}
