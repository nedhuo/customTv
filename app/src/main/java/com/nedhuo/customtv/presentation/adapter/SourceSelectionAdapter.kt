package com.nedhuo.customtv.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.nedhuo.customtv.databinding.ItemSourceSelectionBinding
import com.nedhuo.customtv.domain.model.VideoSource

class SourceSelectionAdapter(
    private val onSourceSelected: (VideoSource) -> Unit
) : ListAdapter<VideoSource, SourceSelectionAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSourceSelectionBinding.inflate(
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
        private val binding: ItemSourceSelectionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(source: VideoSource) {
            binding.sourceName.text = source.name
            binding.sourceUrl.text = source.baseUrl
            
            // Highlight if needed, but for now just simple list
            binding.root.setOnClickListener {
                onSourceSelected(source)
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
