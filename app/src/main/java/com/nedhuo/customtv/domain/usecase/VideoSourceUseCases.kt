package com.nedhuo.customtv.domain.usecase

import com.nedhuo.customtv.domain.constant.Constants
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
 * 初始化默认TvBox数据源的用例
 * 
 * 功能：
 * 1. 检查是否已存在默认源，如果存在则直接返回
 * 2. 如果不存在，加载 Constants.DEFAULT_TVBOX_CONFIG_URL 配置源
 * 3. 解析配置源，保存TvBoxSource和站点列表到数据库
 * 4. 自动解析第一个站点的数据
 */
class InitializeDefaultSourceUseCase @Inject constructor(
    private val repository: VideoSourceRepository,
    private val videoRepository: VideoRepository
) {
    suspend operator fun invoke(): Result<VideoSource> {
        return try {
            // 检查是否已存在默认源
            val existingSource = repository.getDefaultSource()
            if (existingSource != null) {
                return Result.success(existingSource)
            }

            // 解析默认TvBox数据源配置
            // 使用 Constants.DEFAULT_TVBOX_CONFIG_URL 作为默认配置源URL
            // 这会解析配置，保存为TvBoxSource，并填充站点列表
            val url = Constants.DEFAULT_TVBOX_CONFIG_URL
            val result = videoRepository.parseVideoList(url)

            if (result != null && result.isConfig) {
                // After parsing, the repository should have set the default source and site
                val defaultSource = repository.getDefaultSource()
                if (defaultSource != null) {
                    // 首次初始化时，解析配置源后自动解析第一个站点的数据
                    parseDefaultSiteData(defaultSource, videoRepository)
                    Result.success(defaultSource)
                } else {
                    Result.failure(Exception("Config parsed but no default site found"))
                }
            } else {
                // 如果解析失败，创建一个默认的站点作为后备方案
                // 这种情况通常发生在配置源URL返回的不是标准TVBox配置格式
                val defaultSource = VideoSource(
                    id = "default_site",
                    tvBoxSourceId = "default",
                    name = "默认站点",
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
    
    /**
     * 解析默认站点的数据
     * 根据站点配置类型使用相应的解析规则
     */
    private suspend fun parseDefaultSiteData(
        site: VideoSource,
        videoRepository: VideoRepository
    ) {
        try {
            // 根据站点类型确定解析URL
            // 优先使用 api 字段，如果没有则使用 baseUrl
            val parseUrl = site.api ?: site.baseUrl
            
            if (parseUrl.isNotBlank()) {
                // 调用解析接口，会根据站点类型自动选择合适的解析策略
                videoRepository.parseVideoList(parseUrl, page = 1, sourceId = site.id)
            }
        } catch (e: Exception) {
            // 解析失败不影响初始化流程，只记录日志
            android.util.Log.e(
                "InitializeDefaultSourceUseCase",
                "解析默认站点数据失败: ${e.message}",
                e
            )
        }
    }
}
