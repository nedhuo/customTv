package com.nedhuo.customtv.data.remote.parser

import android.util.Log

/**
 * 解析日志工具类
 *
 * 【功能说明】
 * 统一管理解析相关的日志输出，方便调试和问题定位
 *
 * 【日志级别说明】
 * - DEBUG: 详细的调试信息（内容预览、解析过程）
 * - INFO: 关键节点信息（解析开始、成功、策略选择）
 * - WARN: 警告信息（可能的问题但不影响运行）
 * - ERROR: 错误信息（解析失败、异常）
 *
 * 【使用方法】
 * ParsingLogger.logRequest(url, content)
 * ParsingLogger.logError("解析失败", exception)
 */
object ParsingLogger {

    private const val TAG = "Parsing"

    /**
     * 最大内容预览长度
     */
    private const val MAX_CONTENT_PREVIEW = 500

    /**
     * 是否启用详细日志（调试时可以设置为 true）
     */
    var verboseMode: Boolean = true

    // ==================== 网络请求日志 ====================

    /**
     * 记录网络请求开始
     */
    fun logRequestStart(url: String) {
        Log.i(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.i(TAG, "【请求开始】URL: $url")
    }

    /**
     * 记录网络响应
     */
    fun logResponse(url: String, content: String, durationMs: Long = 0) {
        val contentLength = content.length
        val contentType = detectContentType(content)

        Log.i(TAG, "【响应成功】耗时: ${durationMs}ms, 长度: $contentLength 字符, 类型: $contentType")

        if (verboseMode) {
            val preview = getContentPreview(content)
            Log.d(TAG, "【响应预览】\n$preview")
        }
    }

    /**
     * 记录网络请求失败
     */
    fun logRequestError(url: String, error: Throwable) {
        Log.e(TAG, "【请求失败】URL: $url")
        Log.e(TAG, "【错误类型】${error.javaClass.simpleName}")
        Log.e(TAG, "【错误信息】${error.message}")

        // 打印详细堆栈
        if (verboseMode) {
            Log.e(TAG, "【详细堆栈】", error)
        }

        // 常见错误提示
        when {
            error.message?.contains("timeout", ignoreCase = true) == true -> {
                Log.e(TAG, "【提示】请求超时，可能是网络慢或服务器响应慢")
            }
            error.message?.contains("Unable to resolve host", ignoreCase = true) == true -> {
                Log.e(TAG, "【提示】DNS解析失败，请检查网络连接或URL是否正确")
            }
            error.message?.contains("Connection refused", ignoreCase = true) == true -> {
                Log.e(TAG, "【提示】连接被拒绝，服务器可能已关闭或端口不正确")
            }
            error.message?.contains("SSL", ignoreCase = true) == true -> {
                Log.e(TAG, "【提示】SSL/TLS证书问题，可能是证书过期或不受信任")
            }
        }
    }

    // ==================== 解析策略日志 ====================

    /**
     * 记录策略选择开始
     */
    fun logStrategySelectionStart(url: String, contentLength: Int) {
        Log.i(TAG, "【策略选择】开始，URL: $url, 内容长度: $contentLength")
    }

    /**
     * 记录策略检测
     */
    fun logStrategyCheck(strategyName: String, isSupported: Boolean, reason: String? = null) {
        val status = if (isSupported) "✓ 匹配" else "✗ 不匹配"
        val reasonStr = if (reason != null) " ($reason)" else ""
        Log.d(TAG, "【策略检测】$strategyName: $status$reasonStr")
    }

    /**
     * 记录策略选择结果
     */
    fun logStrategySelected(strategyName: String) {
        Log.i(TAG, "【策略选中】使用 $strategyName 进行解析")
    }

    /**
     * 记录没有匹配的策略
     */
    fun logNoStrategyMatched(url: String, content: String) {
        Log.e(TAG, "【策略失败】没有找到匹配的解析策略")
        Log.e(TAG, "【URL】$url")
        Log.e(TAG, "【内容类型】${detectContentType(content)}")
        Log.e(TAG, "【内容预览】\n${getContentPreview(content)}")

        // 提供诊断建议
        when (detectContentType(content)) {
            "HTML" -> {
                Log.e(TAG, "【诊断】内容是HTML格式，但HTML解析器不支持。可能原因：")
                Log.e(TAG, "  1. 站点返回了错误页面（如404、503）")
                Log.e(TAG, "  2. 站点需要登录或验证")
                Log.e(TAG, "  3. 被反爬虫机制拦截")
            }
            "JSON" -> {
                Log.e(TAG, "【诊断】内容是JSON格式，但JSON解析器不支持。可能原因：")
                Log.e(TAG, "  1. JSON格式不符合CMS或TvBox规范")
                Log.e(TAG, "  2. 返回了错误响应（检查code/msg字段）")
            }
            "XML" -> {
                Log.e(TAG, "【诊断】内容是XML格式，当前不支持XML解析")
            }
            else -> {
                Log.e(TAG, "【诊断】无法识别的内容格式")
            }
        }
    }

    // ==================== 解析过程日志 ====================

    /**
     * 记录解析开始
     */
    fun logParseStart(strategyName: String, url: String) {
        Log.i(TAG, "【解析开始】策略: $strategyName, URL: $url")
    }

    /**
     * 记录解析成功
     */
    fun logParseSuccess(
        strategyName: String,
        videoCount: Int = 0,
        categoryCount: Int = 0,
        siteCount: Int = 0,
        isConfig: Boolean = false
    ) {
        if (isConfig) {
            Log.i(TAG, "【解析成功】策略: $strategyName, 站点数: $siteCount (配置源)")
        } else {
            Log.i(TAG, "【解析成功】策略: $strategyName, 视频数: $videoCount, 分类数: $categoryCount")
        }
        Log.i(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
    }

    /**
     * 记录解析失败
     */
    fun logParseError(strategyName: String, url: String, error: Throwable, content: String? = null) {
        Log.e(TAG, "【解析失败】策略: $strategyName")
        Log.e(TAG, "【URL】$url")
        Log.e(TAG, "【错误类型】${error.javaClass.simpleName}")
        Log.e(TAG, "【错误信息】${error.message}")

        // JSON解析错误特殊处理
        if (error.message?.contains("Expected", ignoreCase = true) == true ||
            error.message?.contains("Unterminated", ignoreCase = true) == true ||
            error.message?.contains("Malformed", ignoreCase = true) == true
        ) {
            Log.e(TAG, "【诊断】JSON格式错误，可能原因：")
            Log.e(TAG, "  1. 响应不是有效的JSON（可能是HTML错误页）")
            Log.e(TAG, "  2. JSON包含特殊字符未正确转义")
            Log.e(TAG, "  3. JSON被截断或不完整")

            if (content != null) {
                Log.e(TAG, "【原始内容预览】\n${getContentPreview(content)}")
            }
        }

        // 打印详细堆栈
        if (verboseMode) {
            Log.e(TAG, "【详细堆栈】", error)
        }

        Log.e(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
    }

    // ==================== 数据详情日志 ====================

    /**
     * 记录视频数据示例
     */
    fun logVideoSample(videos: List<Any>, maxCount: Int = 3) {
        if (!verboseMode || videos.isEmpty()) return

        Log.d(TAG, "【视频示例】前 ${minOf(videos.size, maxCount)} 个：")
        videos.take(maxCount).forEachIndexed { index, video ->
            Log.d(TAG, "  ${index + 1}. $video")
        }
        if (videos.size > maxCount) {
            Log.d(TAG, "  ... 还有 ${videos.size - maxCount} 个")
        }
    }

    /**
     * 记录站点数据示例
     */
    fun logSiteSample(sites: List<Any>, maxCount: Int = 5) {
        if (!verboseMode || sites.isEmpty()) return

        Log.d(TAG, "【站点示例】前 ${minOf(sites.size, maxCount)} 个：")
        sites.take(maxCount).forEachIndexed { index, site ->
            Log.d(TAG, "  ${index + 1}. $site")
        }
        if (sites.size > maxCount) {
            Log.d(TAG, "  ... 还有 ${sites.size - maxCount} 个")
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 检测内容类型
     */
    fun detectContentType(content: String): String {
        val trimmed = content.trim()
        return when {
            trimmed.isEmpty() -> "EMPTY"
            trimmed.startsWith("{") && trimmed.endsWith("}") -> "JSON"
            trimmed.startsWith("[") && trimmed.endsWith("]") -> "JSON_ARRAY"
            trimmed.startsWith("<?xml") || trimmed.startsWith("<rss") -> "XML"
            trimmed.startsWith("<!DOCTYPE") || trimmed.startsWith("<html") ||
                trimmed.contains("<head>") || trimmed.contains("<body>") -> "HTML"
            else -> "UNKNOWN"
        }
    }

    /**
     * 获取内容预览
     */
    fun getContentPreview(content: String, maxLength: Int = MAX_CONTENT_PREVIEW): String {
        val trimmed = content.trim()
        return if (trimmed.length <= maxLength) {
            trimmed
        } else {
            "${trimmed.take(maxLength)}\n... [截断，总长度: ${trimmed.length}]"
        }
    }

    /**
     * 检查JSON是否包含特定字段
     */
    fun hasJsonField(content: String, fieldName: String): Boolean {
        return content.contains("\"$fieldName\"")
    }

    /**
     * 提取JSON中的错误信息（如果有）
     */
    fun extractJsonError(content: String): String? {
        // 尝试提取常见的错误字段
        val patterns = listOf(
            """"msg"\s*:\s*"([^"]+)"""",
            """"message"\s*:\s*"([^"]+)"""",
            """"error"\s*:\s*"([^"]+)"""",
            """"err"\s*:\s*"([^"]+)""""
        )

        for (pattern in patterns) {
            val match = Regex(pattern).find(content)
            if (match != null) {
                return match.groupValues[1]
            }
        }

        // 检查code字段
        val codeMatch = Regex(""""code"\s*:\s*(\d+)""").find(content)
        val code = codeMatch?.groupValues?.get(1)?.toIntOrNull()
        if (code != null && code != 1 && code != 200) {
            return "响应码: $code"
        }

        return null
    }
}
