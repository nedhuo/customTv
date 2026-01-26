package com.nedhuo.customtv.presentation.ui.fragment

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.nedhuo.customtv.R
import com.nedhuo.customtv.databinding.FragmentHomeBinding
import com.nedhuo.customtv.domain.constant.Constants
import com.nedhuo.customtv.domain.constant.Constants.GRID_COLUMN_COUNT
import com.nedhuo.customtv.domain.constant.Constants.LOAD_MORE_THRESHOLD
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoCategory
import com.nedhuo.customtv.presentation.adapter.VideoAdapter
import com.nedhuo.customtv.presentation.viewmodel.VideoListUiState
import com.nedhuo.customtv.presentation.viewmodel.VideoListViewModel
import com.nedhuo.customtv.util.AppLogger
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * 首页 Fragment，显示视频列表
 */
@AndroidEntryPoint
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: VideoListViewModel by viewModels()
    private lateinit var videoAdapter: VideoAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d("HomeFragment", "【HomeFragment】onViewCreated 开始初始化")
        setupRecyclerView()
        setupSearch()
        setupSiteSelector()
        setupSwipeRefresh()
        observeState()
        Log.d("HomeFragment", "【HomeFragment】onViewCreated 初始化完成")
        // viewModel.loadVideos(DEFAULT_SOURCE_URL) // 移除硬编码加载，改由 currentSource 驱动
    }

    /**
     * 设置站点选择器按钮
     * 点击后弹出站点选择对话框，用于切换当前配置源下的站点
     */
    private fun setupSiteSelector() {
        binding.btnSourceSelector.setOnClickListener {
            showSourceSelectionDialog()
        }
    }

    private fun setupRecyclerView() {
        videoAdapter = VideoAdapter { video -> navigateToDetail(video) }
        val gridLayoutManager = GridLayoutManager(requireContext(), GRID_COLUMN_COUNT)
        
        binding.recyclerView.apply {
            layoutManager = gridLayoutManager
            adapter = videoAdapter
            setHasFixedSize(true)
            
            // 添加滚动监听，实现无限滚动
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)
                    
                    // 只有向下滚动时才检查
                    if (dy <= 0) return
                    
                    val totalItemCount = gridLayoutManager.itemCount
                    val lastVisibleItemPosition = gridLayoutManager.findLastVisibleItemPosition()
                    
                    // 当距离底部还有 LOAD_MORE_THRESHOLD 条时，触发加载更多
                    if (totalItemCount - lastVisibleItemPosition <= LOAD_MORE_THRESHOLD) {
                        if (viewModel.canLoadMore()) {
                            Log.d("HomeFragment", "【无限滚动】触发加载更多，当前位置: $lastVisibleItemPosition, 总数: $totalItemCount")
                            viewModel.loadMoreVideos()
                        }
                    }
                }
            })
        }
    }

    private fun setupSearch() {
        binding.searchInput.setOnEditorActionListener { _, _, _ ->
            val query = binding.searchInput.text.toString()
            if (query.isNotBlank()) {
                viewModel.searchVideos(query)
            }
            true
        }
        
        binding.searchInputLayout.setEndIconOnClickListener {
            showSourceSelectionDialog()
        }
    }
    
    /**
     * 显示站点选择对话框
     * 
     * 【功能】
     * - 显示当前配置源下的所有启用站点列表
     * - 自动过滤掉不支持的站点（Spider/JS 类型需要 jar 支持）
     * - 用户可以选择切换站点
     * - 切换站点后会自动解析站点数据
     */
    private fun showSourceSelectionDialog() {
        val allSites = viewModel.availableSitesForCurrentTvBoxSource.value
        if (allSites.isEmpty()) {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("没有可用站点")
                .setMessage("当前配置源下没有启用的站点，请前往设置页面添加或启用站点")
                .setPositiveButton("去设置") { dialog, _ ->
                    dialog.dismiss()
                    findNavController().navigate(R.id.settingsFragment)
                }
                .setNegativeButton("取消", null)
                .show()
            return
        }

        // 过滤掉不支持的站点
        val supportedSites = allSites.filter { site ->
            val (canParse, _) = AppLogger.checkSiteParsable(
                siteType = site.type,
                apiUrl = site.api,
                baseUrl = site.baseUrl
            )
            canParse
        }

        val unsupportedCount = allSites.size - supportedSites.size

        if (supportedSites.isEmpty()) {
            val message = if (unsupportedCount > 0) {
                "当前配置源下有 ${allSites.size} 个站点，但全部是 Spider/JS 类型，需要 jar 支持，暂不可用"
            } else {
                "当前配置源下没有可用的站点"
            }
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("没有可用站点")
                .setMessage(message)
                .setPositiveButton("去设置") { dialog, _ ->
                    dialog.dismiss()
                    findNavController().navigate(R.id.settingsFragment)
                }
                .setNegativeButton("取消", null)
                .show()
            return
        }

        val dialogTitle = if (unsupportedCount > 0) {
            "切换站点（$unsupportedCount 个不支持）"
        } else {
            "切换站点"
        }
        
        val siteNames = supportedSites.map { it.name }.toTypedArray()
        val currentSite = viewModel.currentSource.value
        val checkedItem = supportedSites.indexOfFirst { it.id == currentSite?.id }.takeIf { it != -1 } ?: 0
        
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(dialogTitle)
            .setMessage("选择要使用的站点，切换后会自动解析站点数据")
            .setSingleChoiceItems(siteNames, checkedItem) { dialog, which ->
                val selectedSite = supportedSites[which]
                // 切换站点，会自动解析站点数据
                viewModel.switchSource(selectedSite)
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
    }

    private fun observeState() {
        Log.d("HomeFragment", "【HomeFragment】开始观察 ViewModel 状态")
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { 
                    viewModel.uiState.collect { state -> 
                        Log.d("HomeFragment", "【UI状态变化】${state.javaClass.simpleName}")
                        handleUiState(state) 
                    } 
                }
                launch { 
                    viewModel.selectedCategory.collect { category -> 
                        Log.d("HomeFragment", "【分类选择变化】${category?.name ?: "全部"}")
                        updateCategorySelection(category) 
                    } 
                }
                launch { 
                    viewModel.currentSource.collect { source -> 
                        Log.d("HomeFragment", "【当前站点变化】${source?.name ?: "未选择站点"}, ID: ${source?.id ?: "null"}")
                        binding.btnSourceSelector.text = source?.name ?: "未选择站点"
                    } 
                }
                launch {
                    viewModel.availableSitesForCurrentTvBoxSource.collect { sites ->
                        Log.d("HomeFragment", "【当前配置源下的启用站点列表变化】站点数量: ${sites.size}")
                        // 当可用站点列表发生变化时，更新按钮状态
                        if (sites.isNotEmpty()) {
                            binding.btnSourceSelector.isEnabled = true
                            Log.d("HomeFragment", "【当前配置源下的启用站点列表】前3个站点: ${sites.take(3).joinToString(", ") { it.name }}")
                        } else {
                            Log.w("HomeFragment", "【当前配置源下的启用站点列表】没有可用站点")
                            binding.btnSourceSelector.isEnabled = false
                        }
                    }
                }
            }
        }
    }

    private fun handleUiState(state: VideoListUiState) {
        binding.swipeRefresh.isRefreshing = false
        Log.d("HomeFragment", "【处理UI状态】${state.javaClass.simpleName}")
        when (state) {
            is VideoListUiState.Loading -> {
                Log.d("HomeFragment", "【UI状态】显示加载中")
                showLoading()
            }
            is VideoListUiState.Success -> {
                Log.i("HomeFragment", "【UI状态】显示成功，视频数量: ${state.videos.size}, 分类数量: ${state.categories.size}")
                // 输出前3个视频信息
                state.videos.take(3).forEachIndexed { index, video ->
                    Log.d("HomeFragment", "【视频数据示例 ${index + 1}】标题: ${video.title}, 分类: ${video.category}, URL: ${video.url}")
                }
                showSuccess(state)
            }
            is VideoListUiState.Error -> {
                Log.e("HomeFragment", "【UI状态】显示错误: ${state.message}")
                showError(state)
            }
            else -> {
                Log.d("HomeFragment", "【UI状态】隐藏所有视图")
                hideAllViews()
            }
        }
    }

    private fun showLoading() {
        binding.progressBar.isVisible = true
        binding.recyclerView.isVisible = false
        binding.emptyView.isVisible = false
    }

    private fun showSuccess(state: VideoListUiState.Success) {
        binding.progressBar.isVisible = false
        binding.recyclerView.isVisible = state.videos.isNotEmpty()
        binding.emptyView.isVisible = state.videos.isEmpty()
        
        // 显示/隐藏底部加载指示器
        binding.loadMoreProgress.isVisible = state.isLoadingMore
        
        Log.d("HomeFragment", "【显示成功】视频数量: ${state.videos.size}, 页码: ${state.currentPage}, 加载更多: ${state.isLoadingMore}, 还有更多: ${state.hasMoreData}")
        
        // 更新视频列表
        videoAdapter.submitList(state.videos)
        
        // 更新分类（只在首页或分类变化时）
        if (state.categories.isNotEmpty()) {
            updateCategories(state.categories)
        }
        
        // 显示分页信息提示
        updatePaginationInfo(state)
    }
    
    /**
     * 更新分页信息提示
     */
    private fun updatePaginationInfo(state: VideoListUiState.Success) {
        val videoCount = state.videos.size
        val maxCount = Constants.HOME_MAX_VIDEO_COUNT
        
        val infoText = when {
            !state.hasMoreData && videoCount >= maxCount -> 
                "已显示 $videoCount 条（已达上限）"
            !state.hasMoreData -> 
                "已显示全部 $videoCount 条"
            state.isLoadingMore -> 
                "正在加载更多..."
            else -> 
                "已加载 $videoCount 条，上滑加载更多"
        }
        
        // 如果布局中有分页信息 TextView，更新它（可选）
        // binding.paginationInfo?.text = infoText
        Log.d("HomeFragment", "【分页信息】$infoText")
    }

    private fun showError(state: VideoListUiState.Error) {
        binding.progressBar.isVisible = false
        binding.recyclerView.isVisible = false
        binding.emptyView.isVisible = true
        binding.emptyView.text = state.message
        Log.e("HomeFragment", "【显示错误】错误消息: ${state.message}")
    }

    private fun hideAllViews() {
        binding.progressBar.isVisible = false
    }

    private fun updateCategories(categories: List<VideoCategory>) {
        Log.d("HomeFragment", "【更新分类】分类数量: ${categories.size}")
        binding.categoryChipGroup.removeAllViews()
        addAllChip()
        val displayCategories = categories.take(Constants.DEFAULT_CATEGORY_LIMIT)
        Log.d("HomeFragment", "【更新分类】显示分类数量: ${displayCategories.size}（限制: ${Constants.DEFAULT_CATEGORY_LIMIT}）")
        displayCategories.forEachIndexed { index, category -> 
            Log.d("HomeFragment", "【更新分类】添加分类 ${index + 1}: ${category.name}")
            addCategoryChip(category) 
        }
    }

    private fun addAllChip() {
        val allChip = Chip(requireContext()).apply {
            text = "全部"
            isCheckable = true
            isChecked = true
            setOnClickListener { viewModel.selectCategory(null) }
        }
        binding.categoryChipGroup.addView(allChip)
    }

    private fun addCategoryChip(category: VideoCategory) {
        val chip = Chip(requireContext()).apply {
            text = category.name
            isCheckable = true
            setOnClickListener { viewModel.selectCategory(category) }
        }
        binding.categoryChipGroup.addView(chip)
    }

    private fun updateCategorySelection(category: VideoCategory?) {
        val chipGroup = binding.categoryChipGroup
        for (i in 0 until chipGroup.childCount) {
            val chip = chipGroup.getChildAt(i) as? Chip
            val isSelected = isChipSelected(chip, i, category)
            chip?.isChecked = isSelected
        }
    }

    private fun isChipSelected(chip: Chip?, index: Int, category: VideoCategory?): Boolean {
        return when {
            category == null && index == 0 -> true
            category != null && chip?.text == category.name -> true
            else -> false
        }
    }

    private fun navigateToDetail(video: Video) {
        val action = HomeFragmentDirections.actionHomeToDetail(video.url)
        findNavController().navigate(action)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
