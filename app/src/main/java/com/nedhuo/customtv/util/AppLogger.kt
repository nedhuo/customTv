package com.nedhuo.customtv.util

import android.util.Log

/**
 * 统一日志管理器
 *
 * 【使用说明】
 * 在 Logcat 中使用以下过滤条件查看所有应用日志：
 * - TAG 过滤: "CustomTV" (可查看所有模块日志)
 * - 或使用正则: "CustomTV.*"
 *
 * 【模块标识】
 * - [Source] 视频源/站点管理
 * - [Parse]  解析相关
 * - [Net]    网络请求
 * - [DB]     数据库操作
 * - [UI]     界面相关
 * - [Service] 后台服务
 *
 * 【日志级别说明】
 * - VERBOSE (v): 详细调试信息，仅开发时使用
 * - DEBUG (d): 调试信息，用于追踪问题
 * - INFO (i): 关键信息，正常流程节点
 * - WARN (w): 警告，可能导致问题但不影响运行
 * - ERROR (e): 错误，影响功能正常运行
 */
object AppLogger {

    /**
     * 全局日志 TAG 前缀
     * 所有日志都以 "CustomTV" 开头，方便统一过滤
     */
    private const val TAG_PREFIX = "CustomTV"

    /**
     * 是否启用详细日志（包含内容预览等）
     * 发布时可设置为 false
     */
    var verboseEnabled: Boolean = true

    /**
     * 最大内容预览长度
     */
    private const val MAX_PREVIEW_LENGTH = 500

    // ==================== 模块 TAG ====================

    const val MODULE_SOURCE = "Source"   // 视频源/站点管理
    const val MODULE_PARSE = "Parse"     // 解析相关
    const val MODULE_NET = "Net"         // 网络请求
    const val MODULE_DB = "DB"           // 数据库操作
    const val MODULE_UI = "UI"           // 界面相关
    const val MODULE_SERVICE = "Service" // 后台服务

    // ==================== 基础日志方法 ====================

    private fun buildTag(module: String, component: String? = null): String {
        return if (component != null) {
            "$TAG_PREFIX.$module.$component"
        } else {
            "$TAG_PREFIX.$module"
        }
    }

    fun v(module: String, message: String, component: String? = null) {
        if (verboseEnabled) {
            Log.v(buildTag(module, component), message)
        }
    }

    fun d(module: String, message: String, component: String? = null) {
        Log.d(buildTag(module, component), message)
    }

    fun i(module: String, message: String, component: String? = null) {
        Log.i(buildTag(module, component), message)
    }

    fun w(module: String, message: String, component: String? = null) {
        Log.w(buildTag(module, component), message)
    }

    fun e(module: String, message: String, component: String? = null, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(buildTag(module, component), message, throwable)
        } else {
            Log.e(buildTag(module, component), message)
        }
    }

    // ==================== 结构化日志方法 ====================

    /**
     * 记录操作开始（带分隔线）
     */
    fun logStart(module: String, operation: String, component: String? = null) {
        i(module, "━━━━━━━━━━ $operation 开始 ━━━━━━━━━━", component)
    }

    /**
     * 记录操作结束（带分隔线）
     */
    fun logEnd(module: String, operation: String, success: Boolean, component: String? = null) {
        val status = if (success) "✓ 成功" else "✗ 失败"
        i(module, "━━━━━━━━━━ $operation $status ━━━━━━━━━━", component)
    }

    /**
     * 记录步骤
     */
    fun logStep(module: String, stepNum: Int, stepName: String, component: String? = null) {
        d(module, "【步骤$stepNum】$stepName", component)
    }

    /**
     * 记录详细信息（缩进格式）
     */
    fun logDetail(module: String, key: String, value: Any?, component: String? = null) {
        d(module, "  $key: ${value ?: "null"}", component)
    }

    /**
     * 记录数据预览（自动截断）
     */
    fun logPreview(module: String, label: String, content: String, component: String? = null) {
        if (!verboseEnabled) return

        val preview = if (content.length > MAX_PREVIEW_LENGTH) {
            "${content.take(MAX_PREVIEW_LENGTH)}...[截断，总长度: ${content.length}]"
        } else {
            content
        }
        v(module, "【$label】\n$preview", component)
    }

    // ==================== 专用日志方法 ====================

    /**
     * 记录站点信息
     */
    fun logSiteInfo(
        siteName: String,
        siteId: String,
        siteType: Int?,
        apiUrl: String?,
        baseUrl: String,
        component: String? = null
    ) {
        i(MODULE_SOURCE, "【站点信息】", component)
        logDetail(MODULE_SOURCE, "名称", siteName, component)
        logDetail(MODULE_SOURCE, "ID", siteId, component)
        logDetail(MODULE_SOURCE, "类型", getSiteTypeDescription(siteType), component)
        logDetail(MODULE_SOURCE, "API", apiUrl, component)
        logDetail(MODULE_SOURCE, "BaseURL", baseUrl, component)
    }

    /**
     * 获取站点类型描述
     */
    fun getSiteTypeDescription(type: Int?): String {
        return when (type) {
            0 -> "0 (XML接口)"
            1 -> "1 (JSON/CMS接口)"
            2 -> "2 (API接口)"
            3 -> "3 (Spider爬虫，需要jar)"
            4 -> "4 (JS接口)"
            else -> "$type (未知类型)"
        }
    }

    /**
     * 检查站点是否可解析
     * 返回: Pair<是否可解析, 原因>
     *
     * 【支持的站点类型】
     * - type=0: XML 接口
     * - type=1: JSON/CMS 接口
     * - type=3: Spider 类型（需要 baseUrl 为有效 HTTP 链接）
     *
     * 【不支持的站点类型】
     * - type=4: JS 类型（需要 JS 引擎）
     */
    fun checkSiteParsable(
        siteType: Int?,
        apiUrl: String?,
        baseUrl: String
    ): Pair<Boolean, String> {
        // 检查 JS 类型（暂不支持）
        if (siteType == 4) {
            return Pair(false, "JS类型站点需要JS引擎支持，当前不支持")
        }

        // Spider 类型站点（type=3）特殊处理
        if (siteType == 3) {
            // Spider 类型优先使用 baseUrl
            val spiderUrl = baseUrl.takeIf { it.isNotBlank() && it.startsWith("http") }
                ?: apiUrl?.takeIf { it.startsWith("http") }

            if (spiderUrl.isNullOrBlank()) {
                return Pair(false, "Spider类型站点缺少有效的HTTP地址（需要baseUrl或api为HTTP链接）")
            }
            return Pair(true, "Spider类型站点可解析")
        }

        // 其他类型：确定要使用的 URL
        val parseUrl = apiUrl ?: baseUrl

        // 检查 URL 是否为空
        if (parseUrl.isBlank()) {
            return Pair(false, "站点URL为空")
        }

        // 检查 URL 格式
        if (!parseUrl.startsWith("http://") && !parseUrl.startsWith("https://")) {
            // 检查是否是 csp_ 开头（Spider 类型的标识，但 type 不是 3）
            if (parseUrl.startsWith("csp_")) {
                // 如果 baseUrl 是有效的 HTTP 链接，也允许
                if (baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
                    return Pair(true, "csp_格式API但有有效baseUrl")
                }
                return Pair(false, "API是csp_格式（Spider类型），但缺少有效的baseUrl")
            }
            return Pair(false, "URL格式无效，不是HTTP链接: ${parseUrl.take(50)}")
        }

        return Pair(true, "站点可解析")
    }

    /**
     * 记录网络请求
     */
    fun logNetworkRequest(url: String, component: String? = null) {
        i(MODULE_NET, "【请求】$url", component)
    }

    /**
     * 记录网络响应
     */
    fun logNetworkResponse(
        url: String,
        success: Boolean,
        contentLength: Int = 0,
        durationMs: Long = 0,
        errorMsg: String? = null,
        component: String? = null
    ) {
        if (success) {
            i(MODULE_NET, "【响应成功】耗时 ${durationMs}ms, 长度 $contentLength 字符", component)
        } else {
            e(MODULE_NET, "【响应失败】$url", component)
            e(MODULE_NET, "  错误: $errorMsg", component)
        }
    }

    /**
     * 记录解析结果
     */
    fun logParseResult(
        strategyName: String,
        isConfig: Boolean,
        videoCount: Int = 0,
        categoryCount: Int = 0,
        siteCount: Int = 0,
        component: String? = null
    ) {
        if (isConfig) {
            i(MODULE_PARSE, "【$strategyName 解析成功】配置源，站点数: $siteCount", component)
        } else {
            i(MODULE_PARSE, "【$strategyName 解析成功】视频: $videoCount, 分类: $categoryCount", component)
        }
    }

    /**
     * 记录错误（带诊断信息）
     */
    fun logError(
        module: String,
        operation: String,
        error: Throwable,
        extraInfo: Map<String, Any?>? = null,
        component: String? = null
    ) {
        e(module, "【$operation 失败】", component)
        e(module, "  错误类型: ${error.javaClass.simpleName}", component)
        e(module, "  错误信息: ${error.message}", component)

        extraInfo?.forEach { (key, value) ->
            e(module, "  $key: $value", component)
        }

        // 诊断常见错误
        diagnoseError(module, error, component)

        // 打印堆栈（仅详细模式）
        if (verboseEnabled) {
            e(module, "【详细堆栈】", component, error)
        }
    }

    /**
     * 诊断常见错误
     */
    private fun diagnoseError(module: String, error: Throwable, component: String?) {
        val message = error.message ?: ""

        when {
            message.contains("timeout", ignoreCase = true) -> {
                w(module, "【诊断】请求超时，可能原因: 网络慢/服务器响应慢/服务器不可用", component)
            }
            message.contains("Unable to resolve host", ignoreCase = true) -> {
                w(module, "【诊断】DNS解析失败，可能原因: 域名不存在/网络未连接/DNS服务器不可用", component)
            }
            message.contains("Connection refused", ignoreCase = true) -> {
                w(module, "【诊断】连接被拒绝，可能原因: 服务器关闭/端口错误/防火墙拦截", component)
            }
            message.contains("SSL", ignoreCase = true) ||
                message.contains("Certificate", ignoreCase = true) -> {
                w(module, "【诊断】SSL/TLS证书问题，可能原因: 证书过期/不受信任", component)
            }
            message.contains("Expected", ignoreCase = true) ||
                message.contains("Malformed", ignoreCase = true) -> {
                w(module, "【诊断】JSON格式错误，可能原因: 响应不是JSON/服务器返回HTML错误页", component)
            }
            message.contains("404") -> {
                w(module, "【诊断】404错误，资源不存在", component)
            }
            message.contains("403") -> {
                w(module, "【诊断】403错误，访问被禁止（可能被反爬虫拦截）", component)
            }
            message.contains("500") || message.contains("502") || message.contains("503") -> {
                w(module, "【诊断】服务器内部错误", component)
            }
        }
    }

    /**
     * 检测内容类型
     */
    fun detectContentType(content: String): String {
        val trimmed = content.trim()
        return when {
            trimmed.isEmpty() -> "EMPTY"
            trimmed.startsWith("{") && trimmed.endsWith("}") -> "JSON对象"
            trimmed.startsWith("[") && trimmed.endsWith("]") -> "JSON数组"
            trimmed.startsWith("<?xml") || trimmed.startsWith("<rss") -> "XML"
            trimmed.startsWith("<!DOCTYPE") || trimmed.startsWith("<html") ||
                trimmed.contains("<head>") || trimmed.contains("<body>") -> "HTML"
            else -> "UNKNOWN"
        }
    }
}
