package com.nedhuo.customtv.data.remote.parser.base

import com.nedhuo.customtv.domain.model.ParseResult
import com.nedhuo.customtv.domain.model.VideoSource

/**
 * 统一解析结果封装
 */
sealed class ParsingResult {
    /**
     * 配置源解析结果（包含多个视频源）
     */
    data class Config(
        val sources: List<VideoSource>,
        val spider: String? = null,
        val wallpaper: String? = null
    ) : ParsingResult()

    /**
     * 内容解析结果（包含视频列表、分类等）
     */
    data class Content(val result: ParseResult) : ParsingResult()
}

/**
 * 解析策略接口
 * 定义通用的解析行为
 */
interface ParsingStrategy {
    /**
     * 判断当前策略是否支持该内容或URL
     */
    fun isSupported(content: String, url: String): Boolean

    /**
     * 执行解析
     */
    suspend fun parse(content: String, url: String): ParsingResult
}
