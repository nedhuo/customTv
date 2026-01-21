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
 * UI State for video list screen
 */
sealed class VideoListUiState {
    data object Idle : VideoListUiState()
    data object Loading : VideoListUiState()
    data class Success(
        val videos: List<Video>,
        val categories: List<VideoCategory>,
        val pageInfo: PageInfo?
    ) : VideoListUiState()
    data class Error(val message: String) : VideoListUiState()
}

/**
 * ViewModel for video list screen
 */
@HiltViewModel
class VideoListViewModel @Inject constructor(
    private val videoRepository: VideoRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<VideoListUiState>(VideoListUiState.Idle)
    val uiState: StateFlow<VideoListUiState> = _uiState.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var currentPage = 1

    init {
        loadCategories()
        loadCachedVideos()
    }

    /**
     * Load video list from URL
     */
    fun loadVideos(sourceUrl: String, page: Int = 1) {
        if (page == 1) {
            _uiState.value = VideoListUiState.Loading
        }

        viewModelScope.launch {
            val result = videoRepository.parseVideoList(sourceUrl, page)
            if (result != null) {
                val currentState = _uiState.value
                val newVideos = if (page == 1) {
                    result.videos
                } else {
                    val existingVideos = (currentState as? VideoListUiState.Success)?.videos.orEmpty()
                    existingVideos + result.videos
                }

                _uiState.value = VideoListUiState.Success(
                    videos = newVideos,
                    categories = result.categories,
                    pageInfo = result.pageInfo
                )
                currentPage = page
            } else {
                _uiState.value = VideoListUiState.Error("Failed to load videos")
            }
        }
    }

    /**
     * Search videos by keyword
     */
    fun searchVideos(keyword: String) {
        if (keyword.isBlank()) {
            loadVideos("http://www.meowtv.vip/")
            return
        }

        _searchQuery.value = keyword
        _uiState.value = VideoListUiState.Loading

        viewModelScope.launch {
            val result = videoRepository.searchVideos(keyword)
            if (result != null) {
                _uiState.value = VideoListUiState.Success(
                    videos = result.videos,
                    categories = result.categories,
                    pageInfo = result.pageInfo
                )
            } else {
                _uiState.value = VideoListUiState.Error("Search failed")
            }
        }
    }

    /**
     * Select a category
     */
    fun selectCategory(category: String?) {
        _selectedCategory.value = category
        if (category == null) {
            loadVideos("http://www.meowtv.vip/")
        } else {
            viewModelScope.launch {
                videoRepository.getVideosByCategory(category).collect { videos ->
                    _uiState.value = VideoListUiState.Success(
                        videos = videos,
                        categories = emptyList(),
                        pageInfo = null
                    )
                }
            }
        }
    }

    /**
     * Load cached videos from database
     */
    private fun loadCachedVideos() {
        viewModelScope.launch {
            videoRepository.getAllVideos().collect { videos ->
                if (_uiState.value is VideoListUiState.Idle) {
                    _uiState.value = VideoListUiState.Success(
                        videos = videos,
                        categories = emptyList(),
                        pageInfo = null
                    )
                }
            }
        }
    }

    /**
     * Load categories
     */
    private fun loadCategories() {
        viewModelScope.launch {
            videoRepository.getAllCategories().collect { categories ->
                val currentState = _uiState.value
                if (currentState is VideoListUiState.Success) {
                    _uiState.value = currentState.copy(categories = categories)
                }
            }
        }
    }

    /**
     * Refresh videos
     */
    fun refresh() {
        val sourceUrl = _selectedCategory.value ?: "http://www.meowtv.vip/"
        val query = _searchQuery.value

        if (query.isNotBlank()) {
            searchVideos(query)
        } else {
            loadVideos(sourceUrl)
        }
    }
}
