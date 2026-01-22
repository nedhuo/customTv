package com.nedhuo.customtv.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nedhuo.customtv.domain.model.*
import com.nedhuo.customtv.domain.repository.VideoRepository
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    private val videoRepository: VideoRepository,
    private val videoSourceRepository: VideoSourceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<VideoListUiState>(VideoListUiState.Idle)
    val uiState: StateFlow<VideoListUiState> = _uiState.asStateFlow()

    private val _selectedCategory = MutableStateFlow<VideoCategory?>(null)
    val selectedCategory: StateFlow<VideoCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
    // 当前选中的源
    val currentSource: StateFlow<VideoSource?> = videoSourceRepository.getCurrentSource()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
        
    // 所有可用源
    val availableSources: StateFlow<List<VideoSource>> = videoSourceRepository.getEnabledSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var currentPage = 1

    init {
        loadCategories()
        // 监听当前源变化，自动刷新数据
        observeCurrentSource()
    }
    
    private fun observeCurrentSource() {
        viewModelScope.launch {
            currentSource.collect { source ->
                if (source != null) {
                    refresh() 
                }
            }
        }
    }

    /**
     * Load video list from URL
     */
    fun loadVideos(sourceUrl: String, page: Int = 1) {
        val currentState = _uiState.value
        if (page == 1 && currentState !is VideoListUiState.Success) {
            _uiState.value = VideoListUiState.Loading
        }

        viewModelScope.launch {
            val result = videoRepository.parseVideoList(sourceUrl, page)
            if (result != null) {
                handleParseResult(result, page)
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
            refresh()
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
    fun selectCategory(category: VideoCategory?) {
        _selectedCategory.value = category
        if (category == null) {
            refresh()
        } else {
            viewModelScope.launch {
                videoRepository.getVideosByCategory(category.name).collect { videos ->
                    _uiState.value = VideoListUiState.Success(
                        videos = videos,
                        categories = emptyList(),
                        pageInfo = null
                    )
                }
            }
        }
    }
    
    fun switchSource(source: VideoSource) {
        viewModelScope.launch {
            videoSourceRepository.updateCurrentSource(source.id)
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
     * Refresh videos based on current context
     */
    fun refresh() {
        val query = _searchQuery.value
        if (query.isNotBlank()) {
            searchVideos(query)
            return
        }
        
        // 如果有选中的分类，重新加载分类数据
        val category = _selectedCategory.value
        if (category != null) {
             selectCategory(category)
             return
        }
        
        // 否则加载当前源的数据
        loadCurrentSourceData(page = 1)
    }
    
    private fun loadCurrentSourceData(page: Int) {
        viewModelScope.launch {
            _uiState.value = VideoListUiState.Loading
            val result = videoRepository.fetchVideosForCurrentSource(page)
            if (result != null) {
                handleParseResult(result, page)
            } else {
                // 如果没有当前源，尝试加载本地缓存
                val videos = videoRepository.getAllVideos().firstOrNull().orEmpty()
                if (videos.isNotEmpty()) {
                     _uiState.value = VideoListUiState.Success(videos, emptyList(), null)
                } else {
                     _uiState.value = VideoListUiState.Idle // 或者提示用户导入源
                }
            }
        }
    }
    
    private fun handleParseResult(result: ParseResult, page: Int) {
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
    }
}
