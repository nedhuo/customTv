package com.nedhuo.customtv.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.nedhuo.customtv.databinding.ItemVideoSourceBinding
import com.nedhuo.customtv.domain.model.ParsingStatus
import com.nedhuo.customtv.domain.model.VideoSource

/**
 * Adapter for video source list
 */
class VideoSourceAdapter(
    private val onSourceEnabledChanged: (VideoSource, Boolean) -> Unit,
    private val onSourceDeleted: (VideoSource) -> Unit,
    private val onSourceParsed: (VideoSource) -> Unit = {}
) : ListAdapter<VideoSource, VideoSourceAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemVideoSourceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: ItemVideoSourceBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentSource: VideoSource? = null

        init {
            binding.sourceSwitch.setOnCheckedChangeListener { _, isChecked ->
                currentSource?.let { source ->
                    if (source.isEnabled != isChecked) {
                        onSourceEnabledChanged(source, isChecked)
                    }
                }
            }

            binding.btnRefresh.setOnClickListener {
                currentSource?.let { source ->
                    onSourceParsed(source)
                }
            }

            binding.btnDelete.setOnClickListener {
                currentSource?.let { source ->
                    onSourceDeleted(source)
                }
            }
        }

        fun bind(source: VideoSource) {
            currentSource = source
            binding.apply {
                sourceName.text = source.name
                sourceUrl.text = source.baseUrl

                // Show parsing status and info
                updateParsingStatus(source)

                // Show last parsed time
                source.lastParsedAt?.let { timestamp ->
                    val timeAgo = getTimeAgo(timestamp)
                    lastParsedText.text = "Last parsed: $timeAgo"
                    lastParsedText.isVisible = true
                } ?: run {
                    lastParsedText.isVisible = false
                }

                // Show video count
                videoCountText.text = "${source.videoCount} videos"
                videoCountText.isVisible = source.videoCount > 0

                // Show error message if parsing failed
                source.lastErrorMessage?.let { error ->
                    errorMessageText.text = "Error: $error"
                    errorMessageText.isVisible = true
                } ?: run {
                    errorMessageText.isVisible = false
                }

                // Temporarily remove listener to prevent triggering during bind
                sourceSwitch.setOnCheckedChangeListener(null)
                sourceSwitch.isChecked = source.isEnabled
                sourceSwitch.setOnCheckedChangeListener { _, isChecked ->
                    currentSource?.let { s ->
                        if (s.isEnabled != isChecked) {
                            onSourceEnabledChanged(s, isChecked)
                        }
                    }
                }
            }
        }

        private fun updateParsingStatus(source: VideoSource) {
            binding.parsingStatusIndicator.isVisible = true
            binding.parsingStatusText.isVisible = true

            when (source.parsingStatus) {
                ParsingStatus.IDLE -> {
                binding.parsingStatusIndicator.setBackgroundColor(
                    android.graphics.Color.parseColor("#E0E0E0")
                )
                binding.parsingStatusText.text = "空闲"
                binding.parsingStatusText.setTextColor(
                    android.graphics.Color.parseColor("#757575")
                )
                binding.parsingProgressBar.isVisible = false
                binding.parsingProgressText.isVisible = false
                }
                ParsingStatus.PARSING -> {
                binding.parsingStatusIndicator.setBackgroundColor(
                    android.graphics.Color.parseColor("#2196F3")
                )
                binding.parsingStatusText.text = "解析中"
                binding.parsingStatusText.setTextColor(
                    android.graphics.Color.parseColor("#2196F3")
                )
                binding.parsingProgressBar.isVisible = true
                binding.parsingProgressBar.isIndeterminate = false

                // Show detailed progress if available
                source.parseProgress?.let { progress ->
                    binding.parsingProgressBar.progress = (progress.progress * 100).toInt()
                    binding.parsingProgressText.text = "${progress.currentStep} (${progress.currentCount}/${progress.totalCount})"
                    binding.parsingProgressText.isVisible = true
                } ?: run {
                    binding.parsingProgressBar.isIndeterminate = true
                    binding.parsingProgressText.isVisible = false
                }
                }
                ParsingStatus.SUCCESS -> {
                binding.parsingStatusIndicator.setBackgroundColor(
                    android.graphics.Color.parseColor("#4CAF50")
                )
                binding.parsingStatusText.text = "成功"
                binding.parsingStatusText.setTextColor(
                    android.graphics.Color.parseColor("#4CAF50")
                )
                binding.parsingProgressBar.isVisible = false
                binding.parsingProgressText.isVisible = false
                }
                ParsingStatus.FAILED -> {
                binding.parsingStatusIndicator.setBackgroundColor(
                    android.graphics.Color.parseColor("#F44336")
                )
                binding.parsingStatusText.text = "失败"
                binding.parsingStatusText.setTextColor(
                    android.graphics.Color.parseColor("#F44336")
                )
                binding.parsingProgressBar.isVisible = false
                binding.parsingProgressText.isVisible = false
                }
            }
        }

        private fun getTimeAgo(timestamp: Long): String {
            val now = System.currentTimeMillis()
            val diff = now - timestamp

            val seconds = diff / 1000
            val minutes = seconds / 60
            val hours = minutes / 60
            val days = hours / 24

            return when {
                seconds < 60 -> "Just now"
                minutes < 60 -> "$minutes min ago"
                hours < 24 -> "$hours hours ago"
                days < 7 -> "$days days ago"
                else -> "${days / 7} weeks ago"
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<VideoSource>() {
        override fun areItemsTheSame(oldItem: VideoSource, newItem: VideoSource): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: VideoSource, newItem: VideoSource): Boolean {
            return oldItem == newItem
        }
    }
}
