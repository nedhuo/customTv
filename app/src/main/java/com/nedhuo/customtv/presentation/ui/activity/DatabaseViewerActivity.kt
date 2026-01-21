package com.nedhuo.customtv.presentation.ui.activity

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.nedhuo.customtv.R
import com.nedhuo.customtv.databinding.ActivityDatabaseViewerBinding
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.presentation.adapter.DatabaseViewerAdapter
import com.nedhuo.customtv.presentation.viewmodel.DatabaseViewerViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Activity for viewing database contents
 */
@AndroidEntryPoint
class DatabaseViewerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDatabaseViewerBinding
    private val viewModel: DatabaseViewerViewModel by viewModels()
    private lateinit var adapter: DatabaseViewerAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDatabaseViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        observeViewModel()
        viewModel.loadAllData()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_database_viewer, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_clear_all -> {
                showClearAllConfirmation()
                true
            }
            R.id.action_refresh -> {
                viewModel.loadAllData()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "数据库查看"
    }

    private fun setupRecyclerView() {
        adapter = DatabaseViewerAdapter(
            onItemClick = { video ->
                showVideoDetails(video)
            },
            onDeleteClick = { video ->
                showDeleteConfirmation(video)
            }
        )

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@DatabaseViewerActivity)
            adapter = this@DatabaseViewerActivity.adapter
            setHasFixedSize(true)
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        handleUiState(state)
                    }
                }

                launch {
                    viewModel.videos.collect { videos ->
                        adapter.submitList(videos)
                        updateStats(videos)
                    }
                }
            }
        }
    }

    private fun handleUiState(state: DatabaseViewerViewModel.UiState) {
        when (state) {
            is DatabaseViewerViewModel.UiState.Idle -> {
                // Do nothing
            }
            is DatabaseViewerViewModel.UiState.Loading -> {
                binding.progressBar.isVisible = true
                binding.recyclerView.isVisible = false
                binding.emptyView.isVisible = false
            }
            is DatabaseViewerViewModel.UiState.Success -> {
                binding.progressBar.isVisible = false
                binding.recyclerView.isVisible = true
                binding.emptyView.isVisible = state.isEmpty
            }
            is DatabaseViewerViewModel.UiState.Error -> {
                binding.progressBar.isVisible = false
                binding.recyclerView.isVisible = false
                binding.emptyView.isVisible = true
                binding.emptyView.text = "加载失败: ${state.message}"
                Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun updateStats(videos: List<Video>) {
        binding.totalVideosText.text = "视频总数: ${videos.size}"

        val categories = videos.mapNotNull { it.category }.distinct()
        binding.totalCategoriesText.text = "分类数: ${categories.size}"

        val firstVideo = videos.firstOrNull()
        binding.lastUpdatedText.text = if (firstVideo != null) {
            val timeAgo = getTimeAgo(firstVideo.createdAt)
            "最后更新: $timeAgo"
        } else {
            "最后更新: 暂无数据"
        }
    }

    private fun showVideoDetails(video: Video) {
        val message = buildString {
            append("标题: ${video.title}\n")
            append("URL: ${video.url}\n")
            if (video.playUrl != null) {
                append("播放地址: ${video.playUrl}\n")
            }
            if (video.thumbnailUrl != null) {
                append("缩略图: ${video.thumbnailUrl}\n")
            }
            if (video.category != null) {
                append("分类: ${video.category}\n")
            }
            if (video.duration != null) {
                val minutes = video.duration!! / 1000 / 60
                append("时长: ${minutes}分钟\n")
            }
            append("来源: ${video.sourceUrl}\n")
            append("创建时间: ${formatTimestamp(video.createdAt)}")
        }

        AlertDialog.Builder(this)
            .setTitle("视频详情")
            .setMessage(message)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun showDeleteConfirmation(video: Video) {
        AlertDialog.Builder(this)
            .setTitle("删除视频")
            .setMessage("确定要删除 '${video.title}' 吗?")
            .setPositiveButton("删除") { _, _ ->
                viewModel.deleteVideo(video.id)
                Snackbar.make(binding.root, "视频已删除", Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showClearAllConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("清空所有数据")
            .setMessage("确定要清空所有视频数据吗？此操作不可恢复！")
            .setPositiveButton("清空") { _, _ ->
                viewModel.clearAllVideos()
                Snackbar.make(binding.root, "所有数据已清空", Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun getTimeAgo(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp

        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24

        return when {
            seconds < 60 -> "刚刚"
            minutes < 60 -> "$minutes 分钟前"
            hours < 24 -> "$hours 小时前"
            days < 7 -> "$days 天前"
            else -> "${days / 7} 周前"
        }
    }

    private fun formatTimestamp(timestamp: Long): String {
        val date = java.util.Date(timestamp)
        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
        return format.format(date)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
