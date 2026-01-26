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
 * 【调用时机】
 * - CustomTvApplication.onCreate() → initializeDefaultVideoSource() → InitializeDefaultSourceUseCase()
 * 
 * 【工作流程】
 * 1. 检查数据库是否已存在默认站点
 *    - 如果存在：直接返回，不重复初始化
 *    - 如果不存在：继续步骤2
 * 2. 解析默认TvBox配置源（Constants.DEFAULT_TVBOX_CONFIG_URL）
 *    - 调用videoRepository.parseVideoList()解析配置
 *    - 解析结果保存TvBoxSource和站点列表到数据库
 * 3. 获取默认站点（通常是第一个站点）
 * 4. 自动解析默认站点的视频数据（调用parseDefaultSiteData()）
 * 
 * 【数据流向】
 * 网络请求配置URL → 解析TvBox JSON → 保存TvBoxSource和站点 → 
 * 解析第一个站点URL → 解析视频列表 → 保存视频到数据库
 * 
 * 【错误处理】
 * - 如果配置解析失败：返回Result.failure（不创建垃圾数据）
 * - 如果解析后找不到默认站点：返回Result.failure
 * - 如果默认站点数据解析失败：只记录日志，不影响初始化流程
 * 
 * 【注意】
 * - 这是应用启动时的初始化流程，只执行一次
 * - 如果数据库已有默认站点，不会重复解析配置源
 */
class InitializeDefaultSourceUseCase @Inject constructor(
    private val repository: VideoSourceRepository,
    private val videoRepository: VideoRepository
) {
    /**
     * 执行初始化默认源
     * 
     * 【返回值】
     * - Result.success(VideoSource): 初始化成功，返回默认站点
     * - Result.failure(Exception): 初始化失败（配置解析失败、找不到默认站点等）
     */
    suspend operator fun invoke(): Result<VideoSource> {
        android.util.Log.i("InitializeDefaultSource", "【初始化默认源】开始初始化默认TvBox数据源")
        return try {
            // 步骤1: 检查是否已存在默认源
            android.util.Log.d("InitializeDefaultSource", "【初始化默认源】检查是否已存在默认源")
            val existingSource = repository.getDefaultSource()
            if (existingSource != null) {
                // 已存在，直接返回（避免重复初始化）
                android.util.Log.i("InitializeDefaultSource", "【初始化默认源】已存在默认源，直接返回: ${existingSource.name}, ID: ${existingSource.id}")
                return Result.success(existingSource)
            }
            android.util.Log.d("InitializeDefaultSource", "【初始化默认源】未找到默认源，开始解析配置")

            // 步骤2: 解析默认TvBox数据源配置
            // 使用 Constants.DEFAULT_TVBOX_CONFIG_URL 作为默认配置源URL
            // 这会解析配置，保存为TvBoxSource，并填充站点列表
            val url = Constants.DEFAULT_TVBOX_CONFIG_URL
            android.util.Log.i("InitializeDefaultSource", "【初始化默认源】开始解析配置源: $url")
            val result = videoRepository.parseVideoList(url)

            if (result != null && result.isConfig) {
                android.util.Log.i("InitializeDefaultSource", "【初始化默认源】配置解析成功，isConfig: ${result.isConfig}")
                // 步骤3: 配置解析成功，获取默认站点
                // 默认站点通常是第一个站点（在VideoRepositoryImpl中设置）
                val defaultSource = repository.getDefaultSource()
                if (defaultSource != null) {
                    android.util.Log.i("InitializeDefaultSource", "【初始化默认源】找到默认站点: ${defaultSource.name}, ID: ${defaultSource.id}")
                    // 步骤4: 首次初始化时，解析配置源后自动解析第一个站点的数据
                    android.util.Log.d("InitializeDefaultSource", "【初始化默认源】开始解析默认站点数据")
                    parseDefaultSiteData(defaultSource, videoRepository)
                    android.util.Log.i("InitializeDefaultSource", "【初始化默认源】初始化完成")
                    Result.success(defaultSource)
                } else {
                    // 配置解析成功，但找不到默认站点（异常情况）
                    android.util.Log.e("InitializeDefaultSource", "【初始化默认源】错误：配置解析成功，但找不到默认站点")
                    Result.failure(Exception("配置解析成功，但找不到默认站点"))
                }
            } else {
                // 配置解析失败（返回的不是TvBox配置格式）
                android.util.Log.e("InitializeDefaultSource", "【初始化默认源】错误：配置源解析失败，返回的不是TvBox配置格式。result: ${result != null}, isConfig: ${result?.isConfig}")
                // 不应该创建垃圾数据，返回错误
                Result.failure(
                    Exception("配置源解析失败：URL返回的不是标准TVBox配置格式。请检查URL是否正确。")
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("InitializeDefaultSource", "【初始化默认源】异常: ${e.message}", e)
            Result.failure(e)
        }
    }
    
    /**
     * 解析默认站点的数据
     * 
     * 【调用时机】
     * - InitializeDefaultSourceUseCase.invoke()初始化默认源后
     * 
     * 【工作流程】
     * 1. 确定解析URL（优先使用api字段，否则使用baseUrl）
     * 2. 调用videoRepository.parseVideoList()解析视频列表
     * 3. 解析结果自动保存到数据库
     * 
     * 【错误处理】
     * - 解析失败不影响初始化流程，只记录日志
     * - 用户可以在首页手动刷新来重新解析
     * 
     * 【注意】
     * - 这是异步操作，不会阻塞初始化流程
     * - 解析策略由ParsingStrategyFactory自动选择
     */
    private suspend fun parseDefaultSiteData(
        site: VideoSource,
        videoRepository: VideoRepository
    ) {
        android.util.Log.d("InitializeDefaultSource", "【解析默认站点数据】开始解析站点: ${site.name}, ID: ${site.id}")
        try {
            // 根据站点类型确定解析URL
            // 优先使用 api 字段，如果没有则使用 baseUrl
            val parseUrl = site.api ?: site.baseUrl
            android.util.Log.d("InitializeDefaultSource", "【解析默认站点数据】解析URL: $parseUrl (api: ${site.api}, baseUrl: ${site.baseUrl})")
            
            if (parseUrl.isNotBlank()) {
                // 调用解析接口，会根据站点类型自动选择合适的解析策略
                android.util.Log.i("InitializeDefaultSource", "【解析默认站点数据】开始调用解析接口")
                val result = videoRepository.parseVideoList(parseUrl, page = 1, sourceId = site.id)
                if (result != null) {
                    android.util.Log.i("InitializeDefaultSource", "【解析默认站点数据】解析成功，视频数量: ${result.videos.size}, 分类数量: ${result.categories.size}")
                } else {
                    android.util.Log.w("InitializeDefaultSource", "【解析默认站点数据】解析返回null")
                }
            } else {
                android.util.Log.w("InitializeDefaultSource", "【解析默认站点数据】解析URL为空，跳过解析")
            }
        } catch (e: Exception) {
            // 解析失败不影响初始化流程，只记录日志
            android.util.Log.e(
                "InitializeDefaultSource",
                "【解析默认站点数据失败】站点: ${site.name}, URL: ${site.api ?: site.baseUrl}, 错误: ${e.message}",
                e
            )
        }
    }
}
