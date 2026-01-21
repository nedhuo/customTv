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
import com.bumptech.glide.Glide
import com.nedhuo.customtv.R
import com.nedhuo.customtv.databinding.FragmentVideoDetailBinding
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.presentation.ui.activity.VideoPlayerActivity
import com.nedhuo.customtv.presentation.viewmodel.VideoDetailUiState
import com.nedhuo.customtv.presentation.viewmodel.VideoDetailViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Fragment for video detail and playback
 */
@AndroidEntryPoint
class VideoDetailFragment : Fragment() {

    private var _binding: FragmentVideoDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: VideoDetailViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentVideoDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupButtons()
        observeState()
    }

    private fun setupButtons() {
        binding.btnPlay.setOnClickListener {
            val video = viewModel.getCurrentVideo() ?: return@setOnClickListener
            val intent = VideoPlayerActivity.createIntent(requireContext(), video)
            startActivity(intent)
        }

        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    handleUiState(state)
                }
            }
        }
    }

    private fun handleUiState(state: VideoDetailUiState) {
        binding.loadingProgress.isVisible = state is VideoDetailUiState.Loading
        binding.contentLayout.isVisible = state is VideoDetailUiState.Success

        when (state) {
            is VideoDetailUiState.Success -> {
                bindVideo(state.video)
                // Hide download button since feature is not implemented
                binding.btnDownload.isVisible = false
            }
            is VideoDetailUiState.Error -> {
                binding.errorText.text = state.message
                binding.errorText.isVisible = true
            }
            else -> {}
        }
    }

    private fun bindVideo(video: Video) {
        binding.videoTitle.text = video.title
        binding.videoDescription.text = video.description ?: "No description available"

        video.thumbnailUrl?.let { url ->
            Glide.with(this)
                .load(url)
                .placeholder(R.drawable.placeholder_video)
                .into(binding.thumbnailImage)
        }

        video.duration?.let { durationMs ->
            binding.videoDuration.text = formatDuration(durationMs)
            binding.videoDuration.isVisible = true
        } ?: run {
            binding.videoDuration.isVisible = false
        }

        video.category?.let { category ->
            binding.categoryTag.text = category
            binding.categoryTag.isVisible = true
        } ?: run {
            binding.categoryTag.isVisible = false
        }
    }

    private fun formatDuration(durationMs: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(durationMs)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(durationMs) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
