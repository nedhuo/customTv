package com.nedhuo.customtv.presentation.service

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.IBinder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject

/**
 * Foreground service for parsing video sources in background
 * Keeps the app alive during parsing and shows progress via notification
 */
@AndroidEntryPoint
class ParsingService : Service() {

    @Inject
    lateinit var videoRepository: com.nedhuo.customtv.domain.repository.VideoRepository

    @Inject
    lateinit var videoSourceRepository: com.nedhuo.customtv.domain.repository.VideoSourceRepository

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var parsingJob: Job? = null
    private lateinit var notificationHelper: NotificationHelper
    private var currentSourceId: String? = null

    override fun onCreate() {
        super.onCreate()
        notificationHelper = NotificationHelper(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            NotificationHelper.ACTION_STOP_PARSING -> {
                stopParsing()
                return START_NOT_STICKY
            }
            ACTION_PARSE_SOURCE -> {
                val sourceId = intent.getStringExtra(EXTRA_SOURCE_ID)
                val sourceName = intent.getStringExtra(EXTRA_SOURCE_NAME)
                val sourceUrl = intent.getStringExtra(EXTRA_SOURCE_URL)

                if (sourceId != null && sourceUrl != null) {
                    startParsing(sourceId, sourceName ?: sourceId, sourceUrl)
                }
            }
        }

        return START_NOT_STICKY
    }

    /**
     * Start parsing a video source
     */
    private fun startParsing(sourceId: String, sourceName: String, sourceUrl: String) {
        // Cancel any existing parsing
        stopParsing()

        currentSourceId = sourceId

        // Start foreground service with initial notification
        val initialNotification = notificationHelper.createParsingNotification(
            sourceName = sourceName,
            progress = 0f,
            currentStep = "准备解析...",
            currentCount = 0,
            totalCount = 0
        )

        startForeground(NotificationHelper.NOTIFICATION_ID, initialNotification)

        // Send initial progress broadcast
        notificationHelper.sendParsingProgressBroadcast(
            sourceId = sourceId,
            sourceName = sourceName,
            progress = 0f,
            currentStep = "准备解析..."
        )

        // Start parsing in coroutine
        parsingJob = serviceScope.launch {
            try {
                android.util.Log.d("ParsingService", "开始解析: $sourceName, URL: $sourceUrl, ID: $sourceId")

                // Update status to PARSING
                videoSourceRepository.updateParsingStatus(
                    sourceId,
                    com.nedhuo.customtv.domain.model.ParsingStatus.PARSING
                )

                // Parse video list (progress will be updated via repository callbacks)
                val result = videoRepository.parseVideoList(sourceUrl, page = 1, sourceId = sourceId)

                if (result != null) {
                    // Success
                    android.util.Log.d("ParsingService", "解析成功: ${result.videos.size} 个视频")
                    videoSourceRepository.markParsingSuccess(sourceId, result.videos.size)

                    // Send success broadcast and notification
                    notificationHelper.sendParsingSuccessBroadcast(
                        sourceId,
                        sourceName,
                        result.videos.size
                    )
                    notificationHelper.showParsingSuccessNotification(
                        sourceName,
                        result.videos.size
                    )

                    // Update final notification
                    val finalNotification = notificationHelper.createParsingNotification(
                        sourceName = sourceName,
                        progress = 1f,
                        currentStep = "解析完成",
                        currentCount = result.videos.size,
                        totalCount = result.videos.size
                    )
                    notificationHelper.updateParsingNotification(
                        sourceName,
                        1f,
                        "解析完成",
                        result.videos.size,
                        result.videos.size
                    )

                } else {
                    // Failed (null result)
                    android.util.Log.e("ParsingService", "解析返回空结果")
                    throw Exception("解析返回空结果")
                }

            } catch (e: Exception) {
                // Failed with exception
                val errorMessage = e.localizedMessage ?: "未知错误: ${e.javaClass.simpleName}"
                android.util.Log.e("ParsingService", "解析失败: $errorMessage", e)

                videoSourceRepository.markParsingFailed(sourceId, errorMessage)

                // Send failed broadcast and notification
                notificationHelper.sendParsingFailedBroadcast(
                    sourceId,
                    sourceName,
                    errorMessage
                )
                notificationHelper.showParsingFailedNotification(
                    sourceName,
                    errorMessage
                )

                // Update notification with error
                val errorNotification = notificationHelper.createParsingNotification(
                    sourceName = sourceName,
                    progress = 0f,
                    currentStep = "解析失败",
                    currentCount = 0,
                    totalCount = 0
                )
                notificationHelper.updateParsingNotification(
                    sourceName,
                    0f,
                    "解析失败"
                )
            } finally {
                // Stop foreground service after a short delay
                delay(2000)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    /**
     * Stop current parsing
     */
    private fun stopParsing() {
        parsingJob?.cancel()
        parsingJob = null
        currentSourceId = null
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        stopParsing()
        serviceScope.cancel()
        notificationHelper.cancelAllNotifications()
    }

    companion object {
        const val ACTION_PARSE_SOURCE = "com.nedhuo.customtv.ACTION_PARSE_SOURCE"
        const val EXTRA_SOURCE_ID = "source_id"
        const val EXTRA_SOURCE_NAME = "source_name"
        const val EXTRA_SOURCE_URL = "source_url"

        /**
         * Create intent to start parsing a video source
         */
        fun createParseIntent(
            context: android.content.Context,
            sourceId: String,
            sourceName: String,
            sourceUrl: String
        ): Intent {
            return Intent(context, ParsingService::class.java).apply {
                action = ACTION_PARSE_SOURCE
                putExtra(EXTRA_SOURCE_ID, sourceId)
                putExtra(EXTRA_SOURCE_NAME, sourceName)
                putExtra(EXTRA_SOURCE_URL, sourceUrl)
            }
        }
    }
}
