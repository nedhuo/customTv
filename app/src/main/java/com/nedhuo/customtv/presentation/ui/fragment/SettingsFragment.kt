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
import com.google.android.material.snackbar.Snackbar
import com.nedhuo.customtv.databinding.DialogAddSourceBinding
import com.nedhuo.customtv.databinding.FragmentSettingsBinding
import com.nedhuo.customtv.domain.model.VideoSource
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
        // 显示当前选中的站点
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.defaultSource.collect { source ->
                        binding.currentSourceName.text = source?.name ?: "未选择"
                    }
                }
                launch {
                    viewModel.addSourceEvent.collect { event ->
                        handleAddSourceEvent(event)
                    }
                }
            }
        }

        // 切换站点按钮
        binding.btnSwitchSource.setOnClickListener {
            showSourceSelectionDialog()
        }

        // 添加配置源按钮
        binding.btnAddSource.setOnClickListener {
            showAddSourceDialog()
        }
    }

    /**
     * 显示站点选择对话框
     */
    private fun showSourceSelectionDialog() {
        viewLifecycleOwner.lifecycleScope.launch {
            val sources = viewModel.sources.value
            if (sources.isEmpty()) {
                Snackbar.make(
                    binding.root,
                    "没有可用的站点，请先添加配置源",
                    Snackbar.LENGTH_SHORT
                ).show()
                return@launch
            }

            val sourceNames = sources.map { it.name }.toTypedArray()
            val currentSource = viewModel.defaultSource.value
            val checkedItem = sources.indexOfFirst { it.id == currentSource?.id }.takeIf { it != -1 } ?: 0

            AlertDialog.Builder(requireContext())
                .setTitle("切换站点")
                .setSingleChoiceItems(sourceNames, checkedItem) { dialog, which ->
                    val selectedSource = sources[which]
                    // 切换站点会更新当前源并触发解析
                    viewModel.switchSource(selectedSource)
                    dialog.dismiss()
                }
                .setNegativeButton("取消", null)
                .show()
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
