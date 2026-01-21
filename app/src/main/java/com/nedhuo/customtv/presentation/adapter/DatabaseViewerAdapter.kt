package com.nedhuo.customtv.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.nedhuo.customtv.databinding.ItemDatabaseViewerBinding
import com.nedhuo.customtv.domain.model.Video

/**
 * Adapter for database viewer
 */
class DatabaseViewerAdapter(
    private val onItemClick: (Video) -> Unit,
    private val onDeleteClick: (Video) -> Unit
) : ListAdapter<Video, DatabaseViewerAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDatabaseViewerBinding.inflate(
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
        private val binding: ItemDatabaseViewerBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(video: Video) {
            binding.apply {
                titleText.text = video.title
                urlText.text = video.url
                categoryText.text = video.category ?: "未分类"

                // Show duration if available
                video.duration?.let { duration ->
                    val minutes = duration / 1000 / 60
                    durationText.text = "${minutes}分钟"
                    durationText.visibility = android.view.View.VISIBLE
                } ?: run {
                    durationText.visibility = android.view.View.GONE
                }

                // Show play URL if available
                if (video.playUrl != null) {
                    playUrlText.text = video.playUrl
                    playUrlText.visibility = android.view.View.VISIBLE
                } else {
                    playUrlText.visibility = android.view.View.GONE
                }

                // Click listeners
                root.setOnClickListener {
                    onItemClick(video)
                }

                deleteButton.setOnClickListener {
                    onDeleteClick(video)
                }
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<Video>() {
        override fun areItemsTheSame(oldItem: Video, newItem: Video): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Video, newItem: Video): Boolean {
            return oldItem == newItem
        }
    }
}
