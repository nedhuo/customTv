package com.nedhuo.customtv.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nedhuo.customtv.domain.model.VideoSource
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import com.nedhuo.customtv.domain.usecase.*
import com.nedhuo.customtv.presentation.service.ParsingService
import com.nedhuo.customtv.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 视频源管理界面 UI 状态
 */
sealed class VideoSourceUiState {
    data object Idle : VideoSourceUiState()
    data object Loading : VideoSourceUiState()
    data class Success(val sources: List<VideoSource>) : VideoSourceUiState()
    data class Error(val message: String) : VideoSourceUiState()
    data class AddSourceResult(val isSuccess: Boolean, val message: String) : VideoSourceUiState()
    data class DeleteSourceResult(val isSuccess: Boolean, val message: String) : VideoSourceUiState()
}

/**
 * 视频源管理界面 ViewModel
 */
@HiltViewModel
class VideoSourceViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val videoSourceRepository: VideoSourceRepository,
    private val getVideoSourcesUseCase: GetVideoSourcesUseCase,
    private val addVideoSourceUseCase: AddVideoSourceUseCase,
    private val updateVideoSourceUseCase: UpdateVideoSourceUseCase,
    private val deleteVideoSourceUseCase: DeleteVideoSourceUseCase,
    private val setSourceEnabledUseCase: SetSourceEnabledUseCase,
    private val getDefaultSourceUseCase: GetDefaultSourceUseCase,
    private val initializeDefaultSourceUseCase: InitializeDefaultSourceUseCase
) : ViewModel() {

    companion object {
        private const val TAG = "VideoSourceViewModel"
        private const val COMPONENT = "VideoSourceVM"
    }

    private val _uiState = MutableStateFlow<VideoSourceUiState>(VideoSourceUiState.Idle)
    val uiState: StateFlow<VideoSourceUiState> = _uiState.asStateFlow()

    private val _sources = MutableStateFlow<List<VideoSource>>(emptyList())
    val sources: StateFlow<List<VideoSource>> = _sources.asStateFlow()

    private val _defaultSource = MutableStateFlow<VideoSource?>(null)
    val defaultSource: StateFlow<VideoSource?> = _defaultSource.asStateFlow()

    private val _addSourceEvent = MutableSharedFlow<AddSourceEvent>()
    val addSourceEvent: SharedFlow<AddSourceEvent> = _addSourceEvent.asSharedFlow()

    /**
     * 当前配置源下的所有启用站点列表（响应式Flow）
     *
     * 【数据来源】
     * VideoSourceRepository.getEnabledSitesForCurrentTvBoxSource() → 从数据库sites表获取当前配置源下的启用站点
     *
     * 【用途】
     * - SettingsFragment 切换站点弹窗显示站点列表
     *
     * 【注意】
     * - 只包含当前配置源（TvBoxSource）下的站点
     * - 只包含已启用的站点
     * - 当切换配置源时，此列表会自动更新
     */
    val availableSitesForCurrentTvBoxSource: StateFlow<List<VideoSource>> =
        videoSourceRepository.getEnabledSitesForCurrentTvBoxSource()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadSources()
        loadDefaultSource()
    }

    fun loadSources() {
        viewModelScope.launch {
            _uiState.value = VideoSourceUiState.Loading
            getVideoSourcesUseCase().collect { sourceList ->
                _sources.value = sourceList
                _uiState.value = VideoSourceUiState.Success(sourceList)
            }
        }
    }

    private fun loadDefaultSource() {
        viewModelScope.launch {
            val defaultSource = getDefaultSourceUseCase()
            _defaultSource.value = defaultSource
        }
    }

    /**
     * Initialize default source if not exists
     */
    fun initializeDefaultSource() {
        viewModelScope.launch {
            val result = initializeDefaultSourceUseCase()
            result.fold(
                onSuccess = { source ->
                    _defaultSource.value = source
                    loadSources()
                },
                onFailure = { error ->
                    _uiState.value = VideoSourceUiState.Error(
                        error.localizedMessage ?: "Failed to initialize default source"
                    )
                }
            )
        }
    }

    /**
     * Add a new video source
     */
    fun addSource(name: String, baseUrl: String, priority: Int = 0) {
        viewModelScope.launch {
            _uiState.value = VideoSourceUiState.Loading

            val result = addVideoSourceUseCase(name, baseUrl, priority)
            result.fold(
                onSuccess = { source ->
                    _addSourceEvent.emit(AddSourceEvent.Success(source))
                    loadSources()
                },
                onFailure = { error ->
                    _addSourceEvent.emit(
                        AddSourceEvent.Error(error.localizedMessage ?: "Failed to add source")
                    )
                }
            )
        }
    }

    /**
     * Update an existing video source
     */
    fun updateSource(source: VideoSource) {
        viewModelScope.launch {
            val result = updateVideoSourceUseCase(source)
            result.fold(
                onSuccess = {
                    _addSourceEvent.emit(AddSourceEvent.Success(source))
                    loadSources()
                },
                onFailure = { error ->
                    _addSourceEvent.emit(
                        AddSourceEvent.Error(error.localizedMessage ?: "Failed to update source")
                    )
                }
            )
        }
    }

    /**
     * Delete a video source
     */
    fun deleteSource(source: VideoSource) {
        viewModelScope.launch {
            val result = deleteVideoSourceUseCase(source.id)
            result.fold(
                onSuccess = {
                    loadSources()
                    _addSourceEvent.emit(AddSourceEvent.Deleted(source))
                },
                onFailure = { error ->
                    _addSourceEvent.emit(
                        AddSourceEvent.Error(error.localizedMessage ?: "Failed to delete source")
                    )
                }
            )
        }
    }

    /**
     * Enable or disable a video source
     */
    fun setSourceEnabled(source: VideoSource, enabled: Boolean) {
        viewModelScope.launch {
            val result = setSourceEnabledUseCase(source.id, enabled)
            result.fold(
                onSuccess = {
                    loadSources()
                    if (enabled) {
                        _defaultSource.value = source.copy(isEnabled = true)
                    }
                },
                onFailure = { error ->
                    _addSourceEvent.emit(
                        AddSourceEvent.Error(error.localizedMessage ?: "Failed to update source")
                    )
                }
            )
        }
    }

    /**
     * 切换站点
     * 切换完成后会自动解析站点数据
     */
    fun switchSource(source: VideoSource) {
        AppLogger.logStart(AppLogger.MODULE_SOURCE, "切换站点", COMPONENT)
        AppLogger.logSiteInfo(
            siteName = source.name,
            siteId = source.id,
            siteType = source.type,
            apiUrl = source.api,
            baseUrl = source.baseUrl,
            component = COMPONENT
        )

        // 检查站点是否可解析
        val (canParse, reason) = AppLogger.checkSiteParsable(
            siteType = source.type,
            apiUrl = source.api,
            baseUrl = source.baseUrl
        )

        if (!canParse) {
            AppLogger.w(AppLogger.MODULE_SOURCE, "【站点不支持】$reason", COMPONENT)
            AppLogger.logEnd(AppLogger.MODULE_SOURCE, "切换站点", false, COMPONENT)
            viewModelScope.launch {
                _addSourceEvent.emit(
                    AddSourceEvent.Error("该站点暂不支持解析: $reason")
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                // 1. 更新当前站点
                AppLogger.logStep(AppLogger.MODULE_SOURCE, 1, "更新数据库中的当前站点", COMPONENT)
                videoSourceRepository.updateCurrentSource(source.id)

                // 2. 更新UI状态
                AppLogger.logStep(AppLogger.MODULE_SOURCE, 2, "更新UI状态", COMPONENT)
                _defaultSource.value = source

                // 3. 触发解析站点数据
                AppLogger.logStep(AppLogger.MODULE_SOURCE, 3, "启动解析服务", COMPONENT)
                parseSource(source)
                AppLogger.logEnd(AppLogger.MODULE_SOURCE, "切换站点", true, COMPONENT)
            } catch (e: Exception) {
                AppLogger.logError(
                    AppLogger.MODULE_SOURCE,
                    "切换站点",
                    e,
                    mapOf("站点名称" to source.name, "站点ID" to source.id),
                    COMPONENT
                )
                _addSourceEvent.emit(
                    AddSourceEvent.Error("切换站点失败: ${e.message}")
                )
            }
        }
    }

    /**
     * Parse video source in background service
     *
     * 【URL 选择逻辑】
     * - Spider 类型（type=3）：优先使用 baseUrl（PHP 代理地址）
     * - 其他类型：优先使用 api 字段
     */
    fun parseSource(source: VideoSource) {
        // Spider 类型站点（type=3）优先使用 baseUrl
        val parseUrl = if (source.type == 3) {
            // Spider 类型：优先 baseUrl，其次 api（必须是 HTTP 格式）
            source.baseUrl.takeIf { it.isNotBlank() && it.startsWith("http") }
                ?: source.api?.takeIf { it.startsWith("http") }
                ?: source.baseUrl
        } else {
            // 其他类型：优先 api，其次 baseUrl
            source.api ?: source.baseUrl
        }

        AppLogger.logStart(AppLogger.MODULE_SERVICE, "启动解析服务", COMPONENT)
        AppLogger.logSiteInfo(
            siteName = source.name,
            siteId = source.id,
            siteType = source.type,
            apiUrl = source.api,
            baseUrl = source.baseUrl,
            component = COMPONENT
        )
        AppLogger.logDetail(AppLogger.MODULE_SERVICE, "最终解析URL", parseUrl, COMPONENT)
        if (source.type == 3) {
            AppLogger.i(AppLogger.MODULE_SERVICE, "【Spider类型】使用 Spider 解析策略", COMPONENT)
        }

        // 再次检查 URL 有效性
        if (parseUrl.isBlank()) {
            AppLogger.e(AppLogger.MODULE_SERVICE, "【错误】解析URL为空，无法启动服务", COMPONENT)
            AppLogger.logEnd(AppLogger.MODULE_SERVICE, "启动解析服务", false, COMPONENT)
            return
        }

        // 检查 URL 格式（Spider 类型已在上面特殊处理）
        if (!parseUrl.startsWith("http://") && !parseUrl.startsWith("https://")) {
            AppLogger.e(AppLogger.MODULE_SERVICE, "【错误】解析URL不是HTTP格式: $parseUrl", COMPONENT)
            AppLogger.logEnd(AppLogger.MODULE_SERVICE, "启动解析服务", false, COMPONENT)
            return
        }

        val intent = ParsingService.createParseIntent(
            context = context,
            sourceId = source.id,
            sourceName = source.name,
            sourceUrl = parseUrl,
            sourceType = source.type ?: 1  // 传递站点类型
        )

        try {
            context.startForegroundService(intent)
            AppLogger.i(AppLogger.MODULE_SERVICE, "【成功】前台服务已启动", COMPONENT)
            AppLogger.logEnd(AppLogger.MODULE_SERVICE, "启动解析服务", true, COMPONENT)
        } catch (e: Exception) {
            AppLogger.logError(
                AppLogger.MODULE_SERVICE,
                "启动解析服务",
                e,
                mapOf("URL" to parseUrl),
                COMPONENT
            )
        }
    }

    /**
     * Clear add source event
     */
    fun clearAddSourceEvent() {
        viewModelScope.launch {
            _addSourceEvent.emit(AddSourceEvent.Cleared)
        }
    }
}

/**
 * Events for add/update/delete operations
 */
sealed class AddSourceEvent {
    data class Success(val source: VideoSource) : AddSourceEvent()
    data class Deleted(val source: VideoSource) : AddSourceEvent()
    data class Error(val message: String) : AddSourceEvent()
    data object Cleared : AddSourceEvent()
}
