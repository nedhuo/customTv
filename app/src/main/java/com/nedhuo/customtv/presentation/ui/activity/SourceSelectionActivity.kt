package com.nedhuo.customtv.presentation.ui.activity

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.nedhuo.customtv.databinding.ActivitySourceSelectionBinding
import com.nedhuo.customtv.presentation.adapter.SourceSelectionAdapter
import com.nedhuo.customtv.presentation.viewmodel.VideoListViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SourceSelectionActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySourceSelectionBinding
    private val viewModel: VideoListViewModel by viewModels()
    private lateinit var adapter: SourceSelectionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySourceSelectionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        observeSources()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupRecyclerView() {
        adapter = SourceSelectionAdapter { source ->
            viewModel.switchSource(source)
            finish()
        }

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@SourceSelectionActivity)
            adapter = this@SourceSelectionActivity.adapter
            addItemDecoration(DividerItemDecoration(context, DividerItemDecoration.VERTICAL))
        }
    }

    private fun observeSources() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.availableSitesForCurrentTvBoxSource.collect { sites ->
                    adapter.submitList(sites)
                }
            }
        }
    }
}
