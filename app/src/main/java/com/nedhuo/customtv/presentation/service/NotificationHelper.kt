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
        const val CHANNEL_DESCRIPTION = "显示视频源解析状态"

        const val NOTIFICATION_ID = 1001

        const val ACTION_STOP_PARSING = "com.nedhuo.customtv.ACTION_STOP_PARSING"

        const val EXTRA_SOURCE_ID = "source_id"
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
        currentStep: String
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

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("正在解析: $sourceName")
            .setContentText(currentStep)
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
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
        currentStep: String
    ) {
        val notification = createParsingNotification(
            sourceName,
            currentStep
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
}
