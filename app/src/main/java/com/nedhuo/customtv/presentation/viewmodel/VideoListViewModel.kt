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
 * 视频列表页 ViewModel
 * 
 * 【核心职责】
 * 1. 管理视频列表的UI状态（加载中/成功/错误）
 * 2. 处理站点切换逻辑（切换站点，不是切换配置源）
 * 3. 处理视频解析和数据库加载
 * 4. 处理分类筛选和搜索
 * 
 * 【数据流向】
 * 数据库/网络 → VideoRepository → VideoListViewModel → UI (HomeFragment)
 * 
 * 【关键状态】
 * - uiState: 视频列表UI状态（Idle/Loading/Success/Error）
 * - currentSource: 当前选中的站点（响应式，自动更新UI）
 * - availableSitesForCurrentTvBoxSource: 当前配置源下的所有启用站点列表（用于切换站点弹窗）
 * - selectedCategory: 当前选中的分类（用于筛选）
 * 
 * 【概念区分】
 * - 配置源（TvBoxSource）：从配置URL解析出来的接口源，包含多个站点
 * - 站点（Site/VideoSource）：配置源下的具体站点，用于解析视频列表
 */
@HiltViewModel
class VideoListViewModel @Inject constructor(
    private val videoRepository: VideoRepository,
    private val videoSourceRepository: VideoSourceRepository
) : ViewModel() {

    // UI状态（加载中/成功/错误）
    private val _uiState = MutableStateFlow<VideoListUiState>(VideoListUiState.Idle)
    val uiState: StateFlow<VideoListUiState> = _uiState.asStateFlow()

    // 当前选中的分类
    private val _selectedCategory = MutableStateFlow<VideoCategory?>(null)
    val selectedCategory: StateFlow<VideoCategory?> = _selectedCategory.asStateFlow()

    // 搜索关键词
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
    /**
     * 当前选中的站点（响应式Flow）
     * 
     * 【数据来源】
     * VideoSourceRepository.getCurrentSource() → 从数据库tvbox_sources表获取当前站点
     * 
     * 【更新时机】
     * - 用户切换站点时（switchSource()）
     * - 初始化默认源时（InitializeDefaultSourceUseCase）
     * 
     * 【订阅策略】
     * SharingStarted.WhileSubscribed(5000) - 有订阅者时才开始收集，5秒后停止
     * 
     * 【初始值】
     * null - 如果没有当前站点
     */
    val currentSource: StateFlow<VideoSource?> = videoSourceRepository.getCurrentSource()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
        
    /**
     * 当前配置源下的所有启用站点列表（响应式Flow）
     * 
     * 【数据来源】
     * VideoSourceRepository.getEnabledSitesForCurrentTvBoxSource() → 从数据库sites表获取当前配置源下的启用站点
     * 
     * 【用途】
     * - HomeFragment切换站点弹窗显示站点列表
     * 
     * 【订阅策略】
     * SharingStarted.WhileSubscribed(5000) - 有订阅者时才开始收集
     * 
     * 【初始值】
     * emptyList() - 如果没有站点或没有当前配置源
     * 
     * 【注意】
     * - 只包含当前配置源（TvBoxSource）下的站点
     * - 只包含已启用的站点
     * - 当切换配置源时，此列表会自动更新
     */
    val availableSitesForCurrentTvBoxSource: StateFlow<List<VideoSource>> = 
        videoSourceRepository.getEnabledSitesForCurrentTvBoxSource()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var currentPage = 1
    private var isParsing = false // 防止重复解析的标志

    init {
        // 初始化时加载分类列表
        loadCategories()
        // 监听当前站点变化，自动刷新数据
        observeCurrentSource()
    }
    
    /**
     * 监听当前站点变化
     * 
     * 【调用时机】
     * - ViewModel初始化时（init块）
     * 
     * 【工作流程】
     * 1. 监听currentSource Flow的变化
     * 2. 当站点变化时：
     *    - 如果有站点：从数据库加载该站点的视频数据
     *    - 如果没有站点：显示空闲状态
     * 
     * 【触发场景】
     * - 用户切换站点（switchSource()）
     * - 初始化默认源后
     * - 数据库tvbox_sources表的currentSiteId字段变化
     */
    private fun observeCurrentSource() {
        viewModelScope.launch {
            currentSource.collect { source ->
                android.util.Log.d("VideoListViewModel", "【站点监听】当前站点变化: ${source?.name ?: "null"}, ID: ${source?.id ?: "null"}")
                if (source != null) {
                    // 站点切换后，从数据库加载该站点的数据
                    // 首次进入或切换站点时，从数据库获取已解析的数据
                    android.util.Log.d("VideoListViewModel", "【站点监听】站点存在，开始从数据库加载视频")
                    loadVideosFromDatabase()
                } else {
                    // 如果没有当前站点，显示空闲状态
                    android.util.Log.w("VideoListViewModel", "【站点监听】当前没有站点，显示空闲状态")
                    _uiState.value = VideoListUiState.Idle
                }
            }
        }
    }
    
    /**
     * 从数据库加载当前站点的视频数据
     * 
     * 【调用时机】
     * - observeCurrentSource()检测到站点变化时
     * 
     * 【工作流程】
     * 1. 订阅videoRepository.getAllVideos() Flow（响应式获取视频列表）
     * 2. 如果数据库有数据：直接显示
     * 3. 如果数据库没有数据：
     *    - 检查是否有当前站点
     *    - 检查是否正在解析（避免重复触发）
     *    - 如果条件满足，自动调用parseCurrentSiteData()解析站点数据
     * 
     * 【数据来源】
     * - 数据库videos表（按当前TvBoxSource和当前站点ID过滤）
     * 
     * 【响应式更新】
     * - 当数据库videos表变化时，自动更新UI
     * - 当站点切换时，自动切换数据源
     */
    private fun loadVideosFromDatabase() {
        viewModelScope.launch {
            android.util.Log.d("VideoListViewModel", "【数据库加载】开始从数据库加载视频")
            videoRepository.getAllVideos().collect { videos ->
                android.util.Log.d("VideoListViewModel", "【数据库加载】从数据库获取到 ${videos.size} 个视频")
                val currentState = _uiState.value
                val categories = (currentState as? VideoListUiState.Success)?.categories ?: emptyList()
                
                if (videos.isNotEmpty()) {
                    // 数据库中有数据，直接显示
                    android.util.Log.i("VideoListViewModel", "【数据库加载】数据库有数据，直接显示 ${videos.size} 个视频")
                    _uiState.value = VideoListUiState.Success(
                        videos = videos,
                        categories = categories,
                        pageInfo = null
                    )
                } else {
                    // 数据库中没有数据，可能是首次进入或站点未解析
                    android.util.Log.w("VideoListViewModel", "【数据库加载】数据库没有数据，检查是否需要解析")
                    // 检查是否需要解析当前站点（避免在解析过程中重复触发）
                    val currentSource = currentSource.value
                    if (currentSource != null && !isParsing && currentState !is VideoListUiState.Loading) {
                        // 自动解析当前站点数据
                        android.util.Log.d("VideoListViewModel", "【数据库加载】条件满足，开始自动解析站点数据")
                        parseCurrentSiteData()
                    } else {
                        android.util.Log.d("VideoListViewModel", "【数据库加载】条件不满足，显示空闲状态。currentSource: ${currentSource != null}, isParsing: $isParsing, currentState: ${currentState.javaClass.simpleName}")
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
     * 切换站点
     * 
     * 【调用场景】
     * - HomeFragment.showSourceSelectionDialog() → 用户选择站点 → switchSource()
     * 
     * 【工作流程】
     * 1. 更新数据库tvbox_sources表的currentSiteId字段
     * 2. 自动解析新站点的数据（调用parseCurrentSiteData()）
     * 
     * 【数据流向】
     * 切换站点 → 更新数据库 → currentSource Flow更新 → observeCurrentSource()触发 → 
     * loadVideosFromDatabase() → 显示新站点的视频
     * 
     * 【注意】
     * - 切换站点后会自动触发解析，无需手动刷新
     * - 解析结果会保存到数据库，下次切换回来时直接显示
     */
    fun switchSource(source: VideoSource) {
        android.util.Log.i("VideoListViewModel", "【切换站点】开始切换站点: ${source.name}, ID: ${source.id}")
        viewModelScope.launch {
            // 步骤1: 更新数据库中的当前站点ID
            android.util.Log.d("VideoListViewModel", "【切换站点】更新数据库中的当前站点ID")
            videoSourceRepository.updateCurrentSource(source.id)
            android.util.Log.d("VideoListViewModel", "【切换站点】数据库更新完成")
            
            // 步骤2: 切换站点后，自动解析该站点的数据
            android.util.Log.d("VideoListViewModel", "【切换站点】开始解析新站点数据")
            parseCurrentSiteData()
        }
    }
    
    /**
     * 解析当前站点的数据
     * 
     * 【调用场景】
     * - switchSource()切换站点后
     * - loadVideosFromDatabase()检测到数据库没有数据时
     * 
     * 【工作流程】
     * 1. 检查是否正在解析（防止重复触发）
     * 2. 获取当前站点信息
     * 3. 确定解析URL（优先使用api字段，否则使用baseUrl）
     * 4. 调用videoRepository.parseVideoList()解析
     * 5. 解析结果保存到数据库，UI自动更新
     * 
     * 【解析策略选择】
     * - 由ParsingStrategyFactory自动选择（TvBox配置/CMS JSON/HTML）
     * - 根据站点URL返回的内容格式自动判断
     * 
     * 【错误处理】
     * - 如果没有当前站点：显示错误"当前没有选中的站点"
     * - 如果站点URL为空：显示错误"站点URL为空，无法解析"
     * - 如果解析失败：显示错误"解析站点数据失败"
     * 
     * 【防重复机制】
     * - 使用isParsing标志防止并发解析
     * - 解析完成后自动重置标志
     */
    private suspend fun parseCurrentSiteData() {
        android.util.Log.d("VideoListViewModel", "【解析站点数据】开始解析当前站点数据")
        
        // 防止重复解析
        if (isParsing) {
            android.util.Log.w("VideoListViewModel", "【解析站点数据】正在解析中，跳过重复请求")
            return
        }
        
        // 步骤1: 获取当前站点
        android.util.Log.d("VideoListViewModel", "【解析站点数据】获取当前站点信息")
        val currentSource = videoSourceRepository.getCurrentSource().firstOrNull()
        if (currentSource == null) {
            android.util.Log.e("VideoListViewModel", "【解析站点数据】错误：当前没有选中的站点")
            _uiState.value = VideoListUiState.Error("当前没有选中的站点")
            return
        }
        android.util.Log.d("VideoListViewModel", "【解析站点数据】当前站点: ${currentSource.name}, ID: ${currentSource.id}")
        
        // 步骤2: 确定解析URL
        // 优先使用 api 字段，如果没有则使用 baseUrl
        val parseUrl = currentSource.api ?: currentSource.baseUrl
        android.util.Log.d("VideoListViewModel", "【解析站点数据】解析URL: $parseUrl (api: ${currentSource.api}, baseUrl: ${currentSource.baseUrl})")
        
        if (parseUrl.isBlank()) {
            android.util.Log.e("VideoListViewModel", "【解析站点数据】错误：站点URL为空")
            _uiState.value = VideoListUiState.Error("站点URL为空，无法解析")
            return
        }
        
        // 步骤3: 设置解析标志和UI状态
        isParsing = true
        _uiState.value = VideoListUiState.Loading
        android.util.Log.d("VideoListViewModel", "【解析站点数据】设置解析标志，UI状态: Loading")
        
        try {
            // 步骤4: 调用解析接口
            // 会根据站点URL返回的内容格式自动选择合适的解析策略
            android.util.Log.i("VideoListViewModel", "【解析站点数据】开始调用解析接口")
            val result = videoRepository.parseVideoList(parseUrl, page = 1, sourceId = currentSource.id)
            
            if (result != null) {
                android.util.Log.i("VideoListViewModel", "【解析站点数据】解析成功，视频数量: ${result.videos.size}, 分类数量: ${result.categories.size}")
                // 步骤5: 处理解析结果（更新UI状态）
                handleParseResult(result, page = 1)
            } else {
                android.util.Log.e("VideoListViewModel", "【解析站点数据】解析失败，返回null")
                _uiState.value = VideoListUiState.Error("解析站点数据失败")
            }
        } catch (e: Exception) {
            android.util.Log.e("VideoListViewModel", "【解析站点数据】解析异常: ${e.message}", e)
            _uiState.value = VideoListUiState.Error("解析站点数据失败: ${e.message}")
        } finally {
            // 步骤6: 重置解析标志
            isParsing = false
            android.util.Log.d("VideoListViewModel", "【解析站点数据】重置解析标志")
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
