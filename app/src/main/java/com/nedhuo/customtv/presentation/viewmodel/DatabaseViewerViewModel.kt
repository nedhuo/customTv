package com.nedhuo.customtv.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.repository.VideoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for database viewer
 */
@HiltViewModel
class DatabaseViewerViewModel @Inject constructor(
    private val videoRepository: VideoRepository
) : ViewModel() {

    sealed class UiState {
        data object Idle : UiState()
        data object Loading : UiState()
        data class Success(val isEmpty: Boolean = false) : UiState()
        data class Error(val message: String) : UiState()
    }

    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _videos = MutableStateFlow<List<Video>>(emptyList())
    val videos: StateFlow<List<Video>> = _videos.asStateFlow()

    fun loadAllData() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                videoRepository.getAllVideos().collect { videoList ->
                    _videos.value = videoList
                    _uiState.value = UiState.Success(isEmpty = videoList.isEmpty())
                }
            } catch (e: Exception) {
                _uiState.value = UiState.Error(e.localizedMessage ?: "加载数据失败")
            }
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            try {
                videoRepository.deleteVideo(videoId)
                // 数据会自动更新，因为 Flow 是响应式的
            } catch (e: Exception) {
                // 错误处理
            }
        }
    }

    fun clearAllVideos() {
        viewModelScope.launch {
            try {
                val videos = _videos.value
                videos.forEach { video ->
                    videoRepository.deleteVideo(video.id)
                }
            } catch (e: Exception) {
                // 错误处理
            }
        }
    }
}
