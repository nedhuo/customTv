package com.nedhuo.customtv.domain.constant

/**
 * 项目常量定义
 */
object Constants {
    /**
     * 默认TvBox数据源配置URL
     * 首次进入应用时会自动加载此配置源
     */
    const val DEFAULT_TVBOX_CONFIG_URL: String = "http://www.meowtv.vip"

    /**
     * 默认视频源 URL（已废弃，使用 DEFAULT_TVBOX_CONFIG_URL）
     * @deprecated 使用 DEFAULT_TVBOX_CONFIG_URL 代替
     */
    @Deprecated("使用 DEFAULT_TVBOX_CONFIG_URL 代替")
    const val DEFAULT_SOURCE_URL: String = "http://www.meowtv.vip/"

    /**
     * 默认搜索 URL
     */
    const val DEFAULT_SEARCH_URL: String = "http://www.meowtv.vip/search"

    /**
     * 默认分类显示数量
     */
    const val DEFAULT_CATEGORY_LIMIT: Int = 10

    /**
     * 默认分页大小（每次加载的视频数量）
     */
    const val DEFAULT_PAGE_SIZE: Int = 20

    /**
     * 首页最大显示数量（推荐列表限制）
     */
    const val HOME_MAX_VIDEO_COUNT: Int = 100

    /**
     * 触发加载更多的阈值（距离底部还有多少条时开始加载）
     */
    const val LOAD_MORE_THRESHOLD: Int = 5

    /**
     * 网格布局列数
     */
    const val GRID_COLUMN_COUNT: Int = 2

    /**
     * 默认下载超时时间（毫秒）
     */
    const val DEFAULT_DOWNLOAD_TIMEOUT: Long = 30000L

    /**
     * 最大重试次数
     */
    const val MAX_RETRY_COUNT: Int = 3

    /**
     * 缓存过期时间（毫秒）- 24小时
     */
    const val CACHE_EXPIRE_TIME: Long = 86400000L

    /**
     * 下载状态
     */
    object DownloadStatus {
        const val PENDING: String = "PENDING"
        const val DOWNLOADING: String = "DOWNLOADING"
        const val PAUSED: String = "PAUSED"
        const val COMPLETED: String = "COMPLETED"
        const val FAILED: String = "FAILED"
        const val CANCELLED: String = "CANCELLED"
    }

    /**
     * UTF-8 编码
     */
    const val UTF_8_ENCODING: String = "UTF-8"

    /**
     * 数据库版本
     */
    const val DATABASE_VERSION: Int = 1

    /**
     * 数据库名称
     */
    const val DATABASE_NAME: String = "custom_tv_database"
}
