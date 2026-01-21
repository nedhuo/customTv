package com.nedhuo.customtv.presentation.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nedhuo.customtv.R

/**
 * Notification helper for parsing service
 */
class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "parsing_service"
        const val CHANNEL_NAME = "解析服务"
        const val CHANNEL_DESCRIPTION = "显示视频源解析进度"

        const val NOTIFICATION_ID = 1001

        // Broadcast actions
        const val ACTION_PARSING_PROGRESS = "com.nedhuo.customtv.ACTION_PARSING_PROGRESS"
        const val ACTION_PARSING_SUCCESS = "com.nedhuo.customtv.ACTION_PARSING_SUCCESS"
        const val ACTION_PARSING_FAILED = "com.nedhuo.customtv.ACTION_PARSING_FAILED"
        const val ACTION_STOP_PARSING = "com.nedhuo.customtv.ACTION_STOP_PARSING"

        // Broadcast extras
        const val EXTRA_SOURCE_ID = "source_id"
        const val EXTRA_SOURCE_NAME = "source_name"
        const val EXTRA_PROGRESS = "progress"
        const val EXTRA_CURRENT_STEP = "current_step"
        const val EXTRA_CURRENT_COUNT = "current_count"
        const val EXTRA_TOTAL_COUNT = "total_count"
        const val EXTRA_ERROR_MESSAGE = "error_message"
        const val EXTRA_VIDEO_COUNT = "video_count"
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = CHANNEL_DESCRIPTION
                setSound(null, null)
                enableVibration(false)
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Create parsing progress notification
     */
    fun createParsingNotification(
        sourceName: String,
        progress: Float,
        currentStep: String,
        currentCount: Int,
        totalCount: Int
    ): android.app.Notification {
        val stopIntent = Intent(context, ParsingService::class.java).apply {
            action = ACTION_STOP_PARSING
            putExtra(EXTRA_SOURCE_ID, sourceName)
        }

        val stopPendingIntent = PendingIntent.getService(
            context,
            0,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val progressInt = (progress * 100).toInt()
        val countText = if (totalCount > 0) "($currentCount/$totalCount)" else ""

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("正在解析: $sourceName")
            .setContentText("$currentStep $countText")
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setProgress(100, progressInt, false)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "停止",
                stopPendingIntent
            )
            .build()
    }

    /**
     * Create parsing success notification
     */
    fun createParsingSuccessNotification(
        sourceName: String,
        videoCount: Int
    ): android.app.Notification {
        val notificationIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("解析完成")
            .setContentText("$sourceName 解析成功，共 $videoCount 个视频")
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    /**
     * Create parsing failed notification
     */
    fun createParsingFailedNotification(
        sourceName: String,
        errorMessage: String
    ): android.app.Notification {
        val notificationIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("解析失败")
            .setContentText("$sourceName 解析失败: $errorMessage")
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    /**
     * Update parsing progress notification
     */
    fun updateParsingNotification(
        sourceName: String,
        progress: Float,
        currentStep: String,
        currentCount: Int = 0,
        totalCount: Int = 0
    ) {
        val notification = createParsingNotification(
            sourceName,
            progress,
            currentStep,
            currentCount,
            totalCount
        )

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    /**
     * Show parsing success notification
     */
    fun showParsingSuccessNotification(sourceName: String, videoCount: Int) {
        val notification = createParsingSuccessNotification(sourceName, videoCount)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID + 1, notification)
    }

    /**
     * Show parsing failed notification
     */
    fun showParsingFailedNotification(sourceName: String, errorMessage: String) {
        val notification = createParsingFailedNotification(sourceName, errorMessage)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID + 2, notification)
    }

    /**
     * Cancel all notifications
     */
    fun cancelAllNotifications() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
    }

    /**
     * Send parsing progress broadcast
     */
    fun sendParsingProgressBroadcast(
        sourceId: String,
        sourceName: String,
        progress: Float,
        currentStep: String,
        currentCount: Int = 0,
        totalCount: Int = 0
    ) {
        val intent = Intent(ACTION_PARSING_PROGRESS).apply {
            putExtra(EXTRA_SOURCE_ID, sourceId)
            putExtra(EXTRA_SOURCE_NAME, sourceName)
            putExtra(EXTRA_PROGRESS, progress)
            putExtra(EXTRA_CURRENT_STEP, currentStep)
            putExtra(EXTRA_CURRENT_COUNT, currentCount)
            putExtra(EXTRA_TOTAL_COUNT, totalCount)
        }
        context.sendBroadcast(intent)
    }

    /**
     * Send parsing success broadcast
     */
    fun sendParsingSuccessBroadcast(sourceId: String, sourceName: String, videoCount: Int) {
        val intent = Intent(ACTION_PARSING_SUCCESS).apply {
            putExtra(EXTRA_SOURCE_ID, sourceId)
            putExtra(EXTRA_SOURCE_NAME, sourceName)
            putExtra(EXTRA_VIDEO_COUNT, videoCount)
        }
        context.sendBroadcast(intent)
    }

    /**
     * Send parsing failed broadcast
     */
    fun sendParsingFailedBroadcast(sourceId: String, sourceName: String, errorMessage: String) {
        val intent = Intent(ACTION_PARSING_FAILED).apply {
            putExtra(EXTRA_SOURCE_ID, sourceId)
            putExtra(EXTRA_SOURCE_NAME, sourceName)
            putExtra(EXTRA_ERROR_MESSAGE, errorMessage)
        }
        context.sendBroadcast(intent)
    }
}
