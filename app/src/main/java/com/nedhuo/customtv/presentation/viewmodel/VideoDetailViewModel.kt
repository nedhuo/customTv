package com.nedhuo.customtv.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nedhuo.customtv.domain.model.*
import com.nedhuo.customtv.domain.repository.VideoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.MessageDigest
import javax.inject.Inject

/**
 * 视频详情界面 UI 状态
 */
sealed class VideoDetailUiState {
    data object Idle : VideoDetailUiState()
    data object Loading : VideoDetailUiState()
    data class Success(
        val video: Video,
        val playbackHistory: PlaybackHistory?
    ) : VideoDetailUiState()
    data class Error(val message: String) : VideoDetailUiState()
}

/**
 * 视频详情界面 ViewModel
 */
@HiltViewModel
class VideoDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val videoRepository: VideoRepository
) : ViewModel() {

    private val videoUrl: String = savedStateHandle.get<String>("videoUrl") ?: ""

    private val _uiState = MutableStateFlow<VideoDetailUiState>(VideoDetailUiState.Idle)
    val uiState: StateFlow<VideoDetailUiState> = _uiState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0L)
    val playbackProgress: StateFlow<Long> = _playbackProgress.asStateFlow()

    init {
        if (videoUrl.isNotBlank()) {
            loadVideoDetail(videoUrl)
        }
    }

    /**
     * 加载视频详情
     * @param url 视频页面 URL
     */
    fun loadVideoDetail(url: String) {
        _uiState.value = VideoDetailUiState.Loading
        viewModelScope.launch {
            val video = videoRepository.parseVideoDetail(url)
            if (video != null) {
                videoRepository.saveVideo(video)
                _uiState.value = VideoDetailUiState.Success(
                    video = video,
                    playbackHistory = null
                )
            } else {
                loadVideoFromCache(url)
            }
        }
    }

    private suspend fun loadVideoFromCache(url: String) {
        val cachedVideo = videoRepository.getVideoById(generateVideoId(url))
        if (cachedVideo != null) {
            _uiState.value = VideoDetailUiState.Success(
                video = cachedVideo,
                playbackHistory = null
            )
        } else {
            _uiState.value = VideoDetailUiState.Error("加载视频失败")
        }
    }

    /**
     * 更新播放进度
     * @param progress 播放进度（毫秒）
     */
    fun updatePlaybackProgress(progress: Long) {
        _playbackProgress.value = progress
    }

    /**
     * 获取当前视频
     * @return 当前视频对象，如果未加载则返回 null
     */
    fun getCurrentVideo(): Video? {
        return (_uiState.value as? VideoDetailUiState.Success)?.video
    }

    /**
     * 根据视频 URL 生成唯一 ID
     * @param url 视频页面 URL
     * @return 唯一 ID（MD5 哈希）
     */
    private fun generateVideoId(url: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(url.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
