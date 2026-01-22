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
    private var isParsing = false // 防止重复解析的标志

    init {
        loadCategories()
        // 监听当前源变化，自动刷新数据
        observeCurrentSource()
    }
    
    /**
     * 监听当前站点变化
     * 当站点变化时，从数据库加载该站点的数据
     */
    private fun observeCurrentSource() {
        viewModelScope.launch {
            currentSource.collect { source ->
                if (source != null) {
                    // 站点切换后，从数据库加载该站点的数据
                    // 首次进入或切换站点时，从数据库获取已解析的数据
                    loadVideosFromDatabase()
                } else {
                    // 如果没有当前站点，显示空闲状态
                    _uiState.value = VideoListUiState.Idle
                }
            }
        }
    }
    
    /**
     * 从数据库加载当前站点的视频数据
     * 首页从数据库获取数据展示
     */
    private fun loadVideosFromDatabase() {
        viewModelScope.launch {
            videoRepository.getAllVideos().collect { videos ->
                val currentState = _uiState.value
                val categories = (currentState as? VideoListUiState.Success)?.categories ?: emptyList()
                
                if (videos.isNotEmpty()) {
                    // 数据库中有数据，直接显示
                    _uiState.value = VideoListUiState.Success(
                        videos = videos,
                        categories = categories,
                        pageInfo = null
                    )
                } else {
                    // 数据库中没有数据，可能是首次进入或站点未解析
                    // 检查是否需要解析当前站点（避免在解析过程中重复触发）
                    val currentSource = currentSource.value
                    if (currentSource != null && !isParsing && currentState !is VideoListUiState.Loading) {
                        // 自动解析当前站点数据
                        parseCurrentSiteData()
                    } else {
                        _uiState.value = VideoListUiState.Idle
                    }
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
    
    /**
     * 切换视频源站点
     * 切换完成后，根据站点配置类型使用相应的解析规则解析站点数据
     */
    fun switchSource(source: VideoSource) {
        viewModelScope.launch {
            // 1. 更新当前站点
            videoSourceRepository.updateCurrentSource(source.id)
            
            // 2. 切换站点后，自动解析该站点的数据
            parseCurrentSiteData()
        }
    }
    
    /**
     * 解析当前站点的数据
     * 根据站点配置类型使用相应的解析规则
     */
    private suspend fun parseCurrentSiteData() {
        // 防止重复解析
        if (isParsing) {
            return
        }
        
        val currentSource = videoSourceRepository.getCurrentSource().firstOrNull()
        if (currentSource == null) {
            _uiState.value = VideoListUiState.Error("当前没有选中的站点")
            return
        }
        
        // 根据站点类型确定解析URL
        // 优先使用 api 字段，如果没有则使用 baseUrl
        val parseUrl = currentSource.api ?: currentSource.baseUrl
        
        if (parseUrl.isBlank()) {
            _uiState.value = VideoListUiState.Error("站点URL为空，无法解析")
            return
        }
        
        isParsing = true
        _uiState.value = VideoListUiState.Loading
        
        try {
            // 调用解析接口，会根据站点类型自动选择合适的解析策略
            val result = videoRepository.parseVideoList(parseUrl, page = 1, sourceId = currentSource.id)
            
            if (result != null) {
                handleParseResult(result, page = 1)
            } else {
                _uiState.value = VideoListUiState.Error("解析站点数据失败")
            }
        } finally {
            isParsing = false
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
