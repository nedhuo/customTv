package com.nedhuo.customtv.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nedhuo.customtv.domain.model.VideoSource
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import com.nedhuo.customtv.domain.usecase.*
import com.nedhuo.customtv.presentation.service.ParsingService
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

    private val _uiState = MutableStateFlow<VideoSourceUiState>(VideoSourceUiState.Idle)
    val uiState: StateFlow<VideoSourceUiState> = _uiState.asStateFlow()

    private val _sources = MutableStateFlow<List<VideoSource>>(emptyList())
    val sources: StateFlow<List<VideoSource>> = _sources.asStateFlow()

    private val _defaultSource = MutableStateFlow<VideoSource?>(null)
    val defaultSource: StateFlow<VideoSource?> = _defaultSource.asStateFlow()

    private val _addSourceEvent = MutableSharedFlow<AddSourceEvent>()
    val addSourceEvent: SharedFlow<AddSourceEvent> = _addSourceEvent.asSharedFlow()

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
        viewModelScope.launch {
            try {
                // 1. 更新当前站点
                videoSourceRepository.updateCurrentSource(source.id)
                // 2. 更新UI状态
                _defaultSource.value = source
                // 3. 触发解析站点数据
                parseSource(source)
            } catch (e: Exception) {
                _addSourceEvent.emit(
                    AddSourceEvent.Error("切换站点失败: ${e.message}")
                )
            }
        }
    }

    /**
     * Parse video source in background service
     */
    fun parseSource(source: VideoSource) {
        val intent = ParsingService.createParseIntent(
            context = context,
            sourceId = source.id,
            sourceName = source.name,
            sourceUrl = source.baseUrl
        )

        // Start foreground service with WorkManager or directly
        // For Android O+, we need to startForegroundService
        context.startForegroundService(intent)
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
