package com.nedhuo.customtv.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.nedhuo.customtv.R
import com.nedhuo.customtv.databinding.ItemVideoBinding
import com.nedhuo.customtv.domain.model.Video
import java.util.concurrent.TimeUnit

/**
 * RecyclerView adapter for video list
 */
class VideoAdapter(
    private val onVideoClick: (Video) -> Unit
) : ListAdapter<Video, VideoAdapter.VideoViewHolder>(VideoDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val binding = ItemVideoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VideoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class VideoViewHolder(
        private val binding: ItemVideoBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.root.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onVideoClick(getItem(position))
                }
            }
        }

        fun bind(video: Video) {
            binding.videoTitle.text = video.title

            // Format duration
            video.duration?.let { durationMs ->
                binding.videoDuration.text = formatDuration(durationMs)
                binding.videoDuration.visibility = android.view.View.VISIBLE
            } ?: run {
                binding.videoDuration.visibility = android.view.View.GONE
            }

            // Load thumbnail
            video.thumbnailUrl?.let { url ->
                Glide.with(binding.thumbnailImage)
                    .load(url)
                    .placeholder(R.drawable.placeholder_video)
                    .error(R.drawable.placeholder_video)
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .centerCrop()
                    .into(binding.thumbnailImage)
            } ?: run {
                binding.thumbnailImage.setImageResource(R.drawable.placeholder_video)
            }

            // Show category tag if available
            video.category?.let { category ->
                binding.categoryTag.text = category
                binding.categoryTag.visibility = android.view.View.VISIBLE
            } ?: run {
                binding.categoryTag.visibility = android.view.View.GONE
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
    }

    class VideoDiffCallback : DiffUtil.ItemCallback<Video>() {
        override fun areItemsTheSame(oldItem: Video, newItem: Video): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Video, newItem: Video): Boolean {
            return oldItem == newItem
        }
    }
}
