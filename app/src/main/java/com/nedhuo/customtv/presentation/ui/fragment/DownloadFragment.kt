package com.nedhuo.customtv.presentation.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.nedhuo.customtv.databinding.FragmentDownloadBinding
import dagger.hilt.android.AndroidEntryPoint

/**
 * Fragment for managing downloads (placeholder)
 */
@AndroidEntryPoint
class DownloadFragment : Fragment() {

    private var _binding: FragmentDownloadBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDownloadBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.emptyView.isVisible = true
        binding.emptyView.text = "Download feature coming soon"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
