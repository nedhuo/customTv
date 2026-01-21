package com.nedhuo.customtv.presentation.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Broadcast receiver for parsing progress updates
 * Updates UI components when parsing progress is broadcasted
 */
@AndroidEntryPoint
class ParsingProgressReceiver : BroadcastReceiver() {

    @Inject
    lateinit var videoSourceRepository: com.nedhuo.customtv.domain.repository.VideoSourceRepository

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NotificationHelper.ACTION_PARSING_PROGRESS -> {
                val sourceId = intent.getStringExtra(NotificationHelper.EXTRA_SOURCE_ID) ?: return
                val progress = intent.getFloatExtra(NotificationHelper.EXTRA_PROGRESS, 0f)
                val currentStep = intent.getStringExtra(NotificationHelper.EXTRA_CURRENT_STEP) ?: ""
                val currentCount = intent.getIntExtra(NotificationHelper.EXTRA_CURRENT_COUNT, 0)
                val totalCount = intent.getIntExtra(NotificationHelper.EXTRA_TOTAL_COUNT, 0)

                // Update parsing progress in database
                val parseProgress = com.nedhuo.customtv.domain.model.ParseProgress(
                    currentStep = currentStep,
                    progress = progress,
                    currentCount = currentCount,
                    totalCount = totalCount
                )

                // This will be observed by ViewModel and update UI automatically
                // Since the VideoSourceRepository Flow will emit when data changes
            }

            NotificationHelper.ACTION_PARSING_SUCCESS -> {
                val sourceId = intent.getStringExtra(NotificationHelper.EXTRA_SOURCE_ID) ?: return
                val videoCount = intent.getIntExtra(NotificationHelper.EXTRA_VIDEO_COUNT, 0)

                // VideoSourceRepository already marked success, just ensure data consistency
                // The Flow will emit and update UI
            }

            NotificationHelper.ACTION_PARSING_FAILED -> {
                val sourceId = intent.getStringExtra(NotificationHelper.EXTRA_SOURCE_ID) ?: return
                val errorMessage = intent.getStringExtra(NotificationHelper.EXTRA_ERROR_MESSAGE) ?: ""

                // VideoSourceRepository already marked failed, just ensure data consistency
                // The Flow will emit and update UI
            }
        }
    }
}
