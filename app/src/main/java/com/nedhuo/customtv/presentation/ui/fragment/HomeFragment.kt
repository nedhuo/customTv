package com.nedhuo.customtv.presentation.ui.fragment

import android.os.Bundle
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
import com.google.android.material.chip.Chip
import com.nedhuo.customtv.R
import com.nedhuo.customtv.databinding.FragmentHomeBinding
import com.nedhuo.customtv.domain.constant.Constants
import com.nedhuo.customtv.domain.constant.Constants.DEFAULT_SOURCE_URL
import com.nedhuo.customtv.domain.constant.Constants.GRID_COLUMN_COUNT
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.domain.model.VideoCategory
import com.nedhuo.customtv.presentation.adapter.VideoAdapter
import com.nedhuo.customtv.presentation.viewmodel.VideoListUiState
import com.nedhuo.customtv.presentation.viewmodel.VideoListViewModel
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
        setupRecyclerView()
        setupSearch()
        setupSwipeRefresh()
        observeState()
        viewModel.loadVideos(DEFAULT_SOURCE_URL)
    }

    private fun setupRecyclerView() {
        videoAdapter = VideoAdapter { video -> navigateToDetail(video) }
        binding.recyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), GRID_COLUMN_COUNT)
            adapter = videoAdapter
            setHasFixedSize(true)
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
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { state -> handleUiState(state) } }
                launch { viewModel.selectedCategory.collect { category -> updateCategorySelection(category) } }
            }
        }
    }

    private fun handleUiState(state: VideoListUiState) {
        binding.swipeRefresh.isRefreshing = false
        when (state) {
            is VideoListUiState.Loading -> showLoading()
            is VideoListUiState.Success -> showSuccess(state)
            is VideoListUiState.Error -> showError(state)
            else -> hideAllViews()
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
        videoAdapter.submitList(state.videos)
        updateCategories(state.categories)
    }

    private fun showError(state: VideoListUiState.Error) {
        binding.progressBar.isVisible = false
        binding.recyclerView.isVisible = false
        binding.emptyView.isVisible = true
        binding.emptyView.text = state.message
    }

    private fun hideAllViews() {
        binding.progressBar.isVisible = false
    }

    private fun updateCategories(categories: List<VideoCategory>) {
        binding.categoryChipGroup.removeAllViews()
        addAllChip()
        categories.take(Constants.DEFAULT_CATEGORY_LIMIT).forEach { category -> addCategoryChip(category) }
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
