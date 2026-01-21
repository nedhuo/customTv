package com.nedhuo.customtv.presentation.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.nedhuo.customtv.R
import com.nedhuo.customtv.databinding.DialogAddSourceBinding
import com.nedhuo.customtv.databinding.FragmentSettingsBinding
import com.nedhuo.customtv.domain.model.VideoSource
import com.nedhuo.customtv.presentation.adapter.VideoSourceAdapter
import com.nedhuo.customtv.presentation.ui.activity.DatabaseViewerActivity
import com.nedhuo.customtv.presentation.viewmodel.AddSourceEvent
import com.nedhuo.customtv.presentation.viewmodel.VideoSourceViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Settings fragment with video source management
 */
@AndroidEntryPoint
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: VideoSourceViewModel by viewModels()
    private lateinit var sourceAdapter: VideoSourceAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupVideoSources()
        setupDatabaseSection()
        setupCacheSettings()
        setupPlayerSettings()
        setupAbout()

        // Initialize default source if needed
        viewModel.initializeDefaultSource()
    }

    private fun setupVideoSources() {
        sourceAdapter = VideoSourceAdapter(
            onSourceEnabledChanged = { source, enabled ->
                viewModel.setSourceEnabled(source, enabled)
            },
            onSourceDeleted = { source ->
                showDeleteConfirmation(source)
            },
            onSourceParsed = { source ->
                viewModel.parseSource(source)
            }
        )

        binding.sourcesRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = sourceAdapter
            setHasFixedSize(false)
        }

        binding.btnAddSource.setOnClickListener {
            showAddSourceDialog()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.sources.collect { sources ->
                        sourceAdapter.submitList(sources)
                    }
                }

                launch {
                    viewModel.addSourceEvent.collect { event ->
                        handleAddSourceEvent(event)
                    }
                }
            }
        }
    }

    private fun handleAddSourceEvent(event: AddSourceEvent) {
        when (event) {
            is AddSourceEvent.Success -> {
                Snackbar.make(
                    binding.root,
                    "源 '${event.source.name}' 添加成功",
                    Snackbar.LENGTH_SHORT
                ).show()
                viewModel.clearAddSourceEvent()
            }
            is AddSourceEvent.Deleted -> {
                Snackbar.make(
                    binding.root,
                    "源 '${event.source.name}' 已删除",
                    Snackbar.LENGTH_SHORT
                ).show()
                viewModel.clearAddSourceEvent()
            }
            is AddSourceEvent.Error -> {
                Snackbar.make(
                    binding.root,
                    event.message,
                    Snackbar.LENGTH_LONG
                ).show()
                viewModel.clearAddSourceEvent()
            }
            is AddSourceEvent.Cleared -> { /* No-op */ }
        }
    }

    private fun showAddSourceDialog(existingSource: VideoSource? = null) {
        val dialogBinding = DialogAddSourceBinding.inflate(layoutInflater)

        existingSource?.let { source ->
            dialogBinding.sourceNameInput.setText(source.name)
            dialogBinding.sourceUrlInput.setText(source.baseUrl)
        }

        val title = if (existingSource != null) "Edit Source" else "Add Video Source"

        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setView(dialogBinding.root)
            .setPositiveButton("Save") { _, _ ->
                val name = dialogBinding.sourceNameInput.text.toString()
                val url = dialogBinding.sourceUrlInput.text.toString()

                if (name.isBlank() || url.isBlank()) {
                    Snackbar.make(
                        binding.root,
                        "Please fill in all fields",
                        Snackbar.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                if (existingSource != null) {
                    viewModel.updateSource(
                        existingSource.copy(name = name, baseUrl = url)
                    )
                } else {
                    viewModel.addSource(name, url)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDeleteConfirmation(source: VideoSource) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete Source")
            .setMessage("Are you sure you want to delete '${source.name}'?")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteSource(source)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupDatabaseSection() {
        binding.btnViewDatabase.setOnClickListener {
            val intent = android.content.Intent(requireContext(), DatabaseViewerActivity::class.java)
            startActivity(intent)
        }
    }

    private fun setupCacheSettings() {
        binding.btnClearCache.setOnClickListener {
            // Clear cache
        }

        binding.cacheSizeValue.text = "Calculating..."
    }

    private fun setupPlayerSettings() {
        // Player quality settings
        // Default player settings
    }

    private fun setupAbout() {
        binding.versionText.text = "1.0.0"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
