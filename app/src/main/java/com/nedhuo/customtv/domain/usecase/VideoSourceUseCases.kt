package com.nedhuo.customtv.domain.usecase

import com.nedhuo.customtv.domain.model.VideoSource
import com.nedhuo.customtv.domain.repository.VideoRepository
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject

/**
 * Use case for getting all video sources
 */
class GetVideoSourcesUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    operator fun invoke(): Flow<List<VideoSource>> = repository.getAllSources()
}

/**
 * Use case for getting enabled video sources
 */
class GetEnabledSourcesUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    operator fun invoke(): Flow<List<VideoSource>> = repository.getEnabledSources()
}

/**
 * Use case for getting the default video source
 */
class GetDefaultSourceUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    suspend operator fun invoke(): VideoSource? = repository.getDefaultSource()
}

/**
 * Use case for adding a new video source
 */
class AddVideoSourceUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    suspend operator fun invoke(
        name: String,
        baseUrl: String,
        priority: Int = 0
    ): Result<VideoSource> {
        return try {
            // Validate inputs
            if (name.isBlank()) {
                return Result.failure(IllegalArgumentException("名称不能为空"))
            }
            if (baseUrl.isBlank()) {
                return Result.failure(IllegalArgumentException("URL不能为空"))
            }
            if (!isValidUrl(baseUrl)) {
                return Result.failure(IllegalArgumentException("URL格式不正确"))
            }

            val source = VideoSource(
                id = UUID.randomUUID().toString(),
                tvBoxSourceId = "default",
                name = name.trim(),
                baseUrl = baseUrl.trim().removeTrailingSlash(),
                isEnabled = true,
                priority = priority
            )
            repository.addSource(source)
            Result.success(source)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isValidUrl(url: String): Boolean {
        return try {
            val trimmedUrl = url.trim()
            trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://")
        } catch (e: Exception) {
            false
        }
    }

    private fun String.removeTrailingSlash(): String {
        return if (this.endsWith("/")) {
            this.substring(0, this.length - 1)
        } else {
            this
        }
    }
}

/**
 * Use case for updating a video source
 */
class UpdateVideoSourceUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    suspend operator fun invoke(source: VideoSource): Result<Unit> {
        return try {
            if (source.name.isBlank()) {
                return Result.failure(IllegalArgumentException("名称不能为空"))
            }
            if (source.baseUrl.isBlank()) {
                return Result.failure(IllegalArgumentException("URL不能为空"))
            }

            repository.updateSource(
                source.copy(
                    baseUrl = source.baseUrl.trim().removeTrailingSlash()
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun String.removeTrailingSlash(): String {
        return if (this.endsWith("/")) {
            this.substring(0, this.length - 1)
        } else {
            this
        }
    }
}

/**
 * Use case for deleting a video source
 */
class DeleteVideoSourceUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    suspend operator fun invoke(id: String): Result<Unit> {
        return try {
            repository.deleteSource(id)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * Use case for enabling/disabling a video source
 */
class SetSourceEnabledUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    suspend operator fun invoke(id: String, enabled: Boolean): Result<Unit> {
        return try {
            repository.setSourceEnabled(id, enabled)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * Use case for checking if any video sources exist
 */
class HasVideoSourcesUseCase @Inject constructor(
    private val repository: VideoSourceRepository
) {
    suspend operator fun invoke(): Boolean {
        return try {
            var hasSources = false
            repository.getAllSources().collect { sources ->
                hasSources = sources.isNotEmpty()
                return@collect
            }
            hasSources
        } catch (e: Exception) {
            false
        }
    }
}

/**
 * Use case for initializing default video source
 */
class InitializeDefaultSourceUseCase @Inject constructor(
    private val repository: VideoSourceRepository,
    private val videoRepository: VideoRepository
) {
    suspend operator fun invoke(): Result<VideoSource> {
        return try {
            // Check if default source already exists
            val existingSource = repository.getDefaultSource()
            if (existingSource != null) {
                return Result.success(existingSource)
            }

            // Parse default MeowTV source
            // This will parse the config, save it as a TvBoxSource, and populate sites
            val url = "http://www.meowtv.vip"
            val result = videoRepository.parseVideoList(url)

            if (result != null && result.isConfig) {
                // After parsing, the repository should have set the default source and site
                val defaultSource = repository.getDefaultSource()
                if (defaultSource != null) {
                    Result.success(defaultSource)
                } else {
                    Result.failure(Exception("Config parsed but no default site found"))
                }
            } else {
                // Fallback: Add manually if parsing fails (though this might be just a single site)
                val defaultSource = VideoSource(
                    id = "meowtv_default",
                    tvBoxSourceId = "default",
                    name = "MeowTV",
                    baseUrl = url,
                    isEnabled = true,
                    priority = 0
                )
                repository.addSource(defaultSource)
                Result.success(defaultSource)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
