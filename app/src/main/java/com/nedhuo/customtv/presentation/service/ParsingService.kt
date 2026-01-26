package com.nedhuo.customtv.presentation.service

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.nedhuo.customtv.util.AppLogger
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject

/**
 * Foreground service for parsing video sources in background
 * Keeps the app alive during parsing and shows progress via notification
 */
@AndroidEntryPoint
class ParsingService : Service() {

    companion object {
        private const val TAG = "ParsingService"
        private const val COMPONENT = "ParsingService"
        const val ACTION_PARSE_SOURCE = "com.nedhuo.customtv.ACTION_PARSE_SOURCE"
        const val EXTRA_SOURCE_ID = "source_id"
        const val EXTRA_SOURCE_NAME = "source_name"
        const val EXTRA_SOURCE_URL = "source_url"
        const val EXTRA_SOURCE_TYPE = "source_type"

        /**
         * Create intent to start parsing a video source
         *
         * @param context 上下文
         * @param sourceId 站点 ID
         * @param sourceName 站点名称
         * @param sourceUrl 解析 URL
         * @param sourceType 站点类型（0=XML, 1=JSON, 3=Spider）
         */
        fun createParseIntent(
            context: android.content.Context,
            sourceId: String,
            sourceName: String,
            sourceUrl: String,
            sourceType: Int = 1
        ): android.content.Intent {
            return android.content.Intent(context, ParsingService::class.java).apply {
                action = ACTION_PARSE_SOURCE
                putExtra(EXTRA_SOURCE_ID, sourceId)
                putExtra(EXTRA_SOURCE_NAME, sourceName)
                putExtra(EXTRA_SOURCE_URL, sourceUrl)
                putExtra(EXTRA_SOURCE_TYPE, sourceType)
            }
        }
    }

    @Inject
    lateinit var videoRepository: com.nedhuo.customtv.domain.repository.VideoRepository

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
                val sourceType = intent.getIntExtra(EXTRA_SOURCE_TYPE, 1)

                if (sourceId != null && sourceUrl != null) {
                    startParsing(sourceId, sourceName ?: sourceId, sourceUrl, sourceType)
                }
            }
        }

        return START_NOT_STICKY
    }

    /**
     * Start parsing a video source
     *
     * @param sourceId 站点 ID
     * @param sourceName 站点名称
     * @param sourceUrl 解析 URL
     * @param sourceType 站点类型（0=XML, 1=JSON, 3=Spider）
     */
    private fun startParsing(sourceId: String, sourceName: String, sourceUrl: String, sourceType: Int = 1) {
        AppLogger.logStart(AppLogger.MODULE_SERVICE, "解析站点", COMPONENT)
        AppLogger.logDetail(AppLogger.MODULE_SERVICE, "站点名称", sourceName, COMPONENT)
        AppLogger.logDetail(AppLogger.MODULE_SERVICE, "站点ID", sourceId, COMPONENT)
        AppLogger.logDetail(AppLogger.MODULE_SERVICE, "站点类型", AppLogger.getSiteTypeDescription(sourceType), COMPONENT)
        AppLogger.logDetail(AppLogger.MODULE_SERVICE, "解析URL", sourceUrl, COMPONENT)

        // 检查 URL 有效性
        if (sourceUrl.isBlank()) {
            AppLogger.e(AppLogger.MODULE_SERVICE, "【错误】解析URL为空!", COMPONENT)
            AppLogger.logEnd(AppLogger.MODULE_SERVICE, "解析站点", false, COMPONENT)
            return
        }

        // 检查 URL 格式（Spider 类型已在 ViewModel 中处理）
        if (!sourceUrl.startsWith("http://") && !sourceUrl.startsWith("https://")) {
            AppLogger.e(AppLogger.MODULE_SERVICE, "【错误】URL格式无效: $sourceUrl", COMPONENT)
            AppLogger.logEnd(AppLogger.MODULE_SERVICE, "解析站点", false, COMPONENT)
            return
        }

        // Spider 类型站点特殊标记
        if (sourceType == 3) {
            AppLogger.i(AppLogger.MODULE_SERVICE, "【Spider类型】使用 Spider 解析策略", COMPONENT)
        }

        // Cancel any existing parsing
        stopParsing()

        currentSourceId = sourceId

        // Start foreground service with initial notification
        val initialNotification = notificationHelper.createParsingNotification(
            sourceName = sourceName,
            currentStep = "准备解析..."
        )

        startForeground(NotificationHelper.NOTIFICATION_ID, initialNotification)
        AppLogger.d(AppLogger.MODULE_SERVICE, "前台服务已启动", COMPONENT)

        // Start parsing in coroutine
        parsingJob = serviceScope.launch {
            val startTime = System.currentTimeMillis()
            try {
                AppLogger.logStep(AppLogger.MODULE_SERVICE, 1, "开始网络请求", COMPONENT)
                AppLogger.logNetworkRequest(sourceUrl, COMPONENT)

                notificationHelper.updateParsingNotification(sourceName, "正在解析...")
                val result = videoRepository.parseVideoList(sourceUrl, page = 1, sourceId = sourceId)

                val duration = System.currentTimeMillis() - startTime

                if (result != null) {
                    if (result.isConfig) {
                        AppLogger.i(AppLogger.MODULE_SERVICE, "【配置源解析成功】耗时 ${duration}ms", COMPONENT)
                        AppLogger.i(AppLogger.MODULE_SERVICE, "  这是一个配置源，不是视频内容", COMPONENT)
                        notificationHelper.updateParsingNotification(sourceName, "配置导入成功")
                        notificationHelper.showParsingSuccessNotification(sourceName, 0)
                    } else {
                        AppLogger.i(AppLogger.MODULE_SERVICE, "【视频解析成功】耗时 ${duration}ms", COMPONENT)
                        AppLogger.logDetail(AppLogger.MODULE_SERVICE, "视频数量", result.videos.size, COMPONENT)
                        AppLogger.logDetail(AppLogger.MODULE_SERVICE, "分类数量", result.categories.size, COMPONENT)

                        // 输出前3个视频
                        result.videos.take(3).forEachIndexed { index, video ->
                            AppLogger.d(AppLogger.MODULE_SERVICE, "  视频${index + 1}: ${video.title}", COMPONENT)
                        }

                        notificationHelper.updateParsingNotification(sourceName, "解析完成")

                        if (result.videos.isNotEmpty()) {
                            val firstVideo = result.videos.first()
                            AppLogger.logStep(AppLogger.MODULE_SERVICE, 2, "解析视频详情: ${firstVideo.title}", COMPONENT)

                            notificationHelper.updateParsingNotification(
                                sourceName,
                                "正在解析视频详情: ${firstVideo.title}..."
                            )

                            try {
                                val detail = videoRepository.parseVideoDetail(firstVideo.id)
                                if (detail != null) {
                                    AppLogger.d(AppLogger.MODULE_SERVICE, "视频详情解析成功: ${detail.title}", COMPONENT)
                                    AppLogger.logDetail(AppLogger.MODULE_SERVICE, "有播放URL", detail.hasPlayUrl(), COMPONENT)
                                }
                            } catch (e: Exception) {
                                AppLogger.w(AppLogger.MODULE_SERVICE, "视频详情解析失败: ${e.message}", COMPONENT)
                            }
                        }

                        notificationHelper.showParsingSuccessNotification(
                            sourceName,
                            result.videos.size
                        )
                        notificationHelper.updateParsingNotification(
                            sourceName,
                            "解析完成",
                        )
                    }
                    AppLogger.logEnd(AppLogger.MODULE_SERVICE, "解析站点", true, COMPONENT)
                } else {
                    AppLogger.e(AppLogger.MODULE_SERVICE, "【解析失败】返回null (耗时 ${duration}ms)", COMPONENT)
                    AppLogger.e(AppLogger.MODULE_SERVICE, "  可能原因:", COMPONENT)
                    AppLogger.e(AppLogger.MODULE_SERVICE, "  1. 网络请求失败", COMPONENT)
                    AppLogger.e(AppLogger.MODULE_SERVICE, "  2. 内容格式无法识别", COMPONENT)
                    AppLogger.e(AppLogger.MODULE_SERVICE, "  3. 站点返回错误页面", COMPONENT)
                    AppLogger.e(AppLogger.MODULE_SERVICE, "  请在Logcat中过滤 'CustomTV' 查看详细日志", COMPONENT)
                    throw Exception("解析返回空结果，请查看日志获取详细信息")
                }

            } catch (e: Exception) {
                AppLogger.logError(
                    AppLogger.MODULE_SERVICE,
                    "解析站点",
                    e,
                    mapOf("URL" to sourceUrl, "站点" to sourceName),
                    COMPONENT
                )

                val errorMessage = e.localizedMessage ?: "未知错误: ${e.javaClass.simpleName}"
                notificationHelper.showParsingFailedNotification(
                    sourceName,
                    errorMessage
                )
                notificationHelper.updateParsingNotification(
                    sourceName,
                    "解析失败"
                )
            } finally {
                AppLogger.d(AppLogger.MODULE_SERVICE, "2秒后停止服务...", COMPONENT)
                delay(2000)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                AppLogger.d(AppLogger.MODULE_SERVICE, "服务已停止", COMPONENT)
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
}
