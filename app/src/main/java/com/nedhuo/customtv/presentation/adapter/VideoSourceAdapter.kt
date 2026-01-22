package com.nedhuo.customtv.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.nedhuo.customtv.databinding.ItemVideoSourceBinding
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
                parsingStatusIndicator.isVisible = false
                parsingStatusText.isVisible = false
                parsingProgressBar.isVisible = false
                parsingProgressText.isVisible = false
                lastParsedText.isVisible = false
                videoCountText.isVisible = false
                errorMessageText.isVisible = false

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
