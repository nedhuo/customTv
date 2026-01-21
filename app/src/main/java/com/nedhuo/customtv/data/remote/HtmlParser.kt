package com.nedhuo.customtv.data.remote

import com.nedhuo.customtv.domain.model.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result wrapper for parsing operations
 */
open class ParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * HTML parser for extracting video data from web pages
 * Currently configured for meowtv.vip site
 */
@Singleton
class HtmlParser @Inject constructor() {

    /**
     * Parse video list from a category page
     */
    fun parseVideoList(html: String, sourceUrl: String): ParseResult {
        val document = Jsoup.parse(html)

        val videos = parseVideoItems(document)
        val categories = parseCategories(document)
        val pageInfo = parsePageInfo(document, sourceUrl)

        return ParseResult(
            sourceUrl = sourceUrl,
            videos = videos,
            categories = categories,
            pageInfo = pageInfo
        )
    }

    /**
     * Parse video detail page to get playback URL
     */
    fun parseVideoDetail(html: String, pageUrl: String): Video {
        val document = Jsoup.parse(html)

        val videoId = generateVideoId(pageUrl)
        val title = parseTitle(document)
        val description = parseDescription(document)
        val playUrl = parsePlayUrl(document)
        val thumbnailUrl = parseThumbnail(document)

        return Video(
            id = videoId,
            title = title,
            url = pageUrl,
            thumbnailUrl = thumbnailUrl,
            duration = null,
            description = description,
            category = null,
            playUrl = playUrl,
            sourceUrl = pageUrl
        )
    }

    /**
     * Parse search results page
     */
    fun parseSearchResults(html: String, sourceUrl: String, keyword: String): ParseResult {
        val document = Jsoup.parse(html)
        val videos = parseVideoItems(document)
        val categories = parseCategories(document)
        val pageInfo = parsePageInfo(document, sourceUrl)

        return ParseResult(
            sourceUrl = sourceUrl,
            videos = videos.map { it.copy(title = it.title) },
            categories = categories,
            pageInfo = pageInfo
        )
    }

    private fun parseVideoItems(document: Document): List<Video> {
        val videos = mutableListOf<Video>()

        // Try common video item selectors
        val selectors = listOf(
            ".video-item",
            ".video-list li",
            ".list-item",
            ".movie-item",
            ".vod-item",
            "[class*='video']",
            "[class*='movie']",
            ".page-content li"
        )

        for (selector in selectors) {
            val elements = document.select(selector)
            if (elements.isNotEmpty()) {
                elements.forEach { element ->
                    try {
                        val video = parseVideoElement(element, document.location())
                        if (video != null) {
                            videos.add(video)
                        }
                    } catch (e: Exception) {
                        // Skip malformed elements
                    }
                }
                if (videos.isNotEmpty()) break
            }
        }

        return videos
    }

    private fun parseVideoElement(element: Element, baseUrl: String): Video? {
        val linkElement = element.selectFirst("a[href]") ?: return null
        val href = linkElement.attr("abs:href") ?: linkElement.attr("href") ?: return null

        // Skip non-video links
        if (href.contains("javascript:") || href.isBlank() || !isValidVideoUrl(href)) {
            return null
        }

        val title = extractTitle(element)
        val thumbnailUrl = extractThumbnail(element)
        val duration = extractDuration(element)
        val description = extractDescription(element)
        val category = extractCategory(element)

        val videoId = generateVideoId(href)

        return Video(
            id = videoId,
            title = title,
            url = href,
            thumbnailUrl = thumbnailUrl,
            duration = duration,
            description = description,
            category = category,
            playUrl = null, // Will be resolved when parsing detail page
            sourceUrl = baseUrl
        )
    }

    private fun parseCategories(document: Document): List<VideoCategory> {
        val categories = mutableListOf<VideoCategory>()

        // Try common category selectors
        val selectors = listOf(
            ".category-list a",
            ".nav-menu a",
            ".menu-item a",
            ".navbar a",
            "[class*='category'] a",
            "[class*='nav'] a"
        )

        for (selector in selectors) {
            val elements = document.select(selector)
            if (elements.isNotEmpty()) {
                elements.forEachIndexed { index, element ->
                    try {
                        val href = element.attr("abs:href") ?: element.attr("href") ?: return@forEachIndexed
                        if (href.isBlank() || href.contains("javascript:")) return@forEachIndexed

                        categories.add(
                            VideoCategory(
                                id = generateVideoId(href),
                                name = element.text().trim(),
                                url = href,
                                description = null,
                                sortOrder = index
                            )
                        )
                    } catch (e: Exception) {
                        // Skip malformed elements
                    }
                }
                if (categories.isNotEmpty()) break
            }
        }

        return categories.distinctBy { it.name }
    }

    private fun parsePageInfo(document: Document, sourceUrl: String): PageInfo? {
        // Try to find pagination info
        val pagination = document.select(".pagination, .page-list, .page-nav, [class*='page']")

        if (pagination.isEmpty()) {
            return null
        }

        val currentPage = extractCurrentPage(document)
        val totalPages = extractTotalPages(document)
        val totalItems = extractTotalItems(document)

        return PageInfo(
            currentPage = currentPage,
            totalPages = totalPages,
            totalItems = totalItems,
            hasNextPage = currentPage < totalPages,
            hasPreviousPage = currentPage > 1
        )
    }

    private fun parseTitle(document: Document): String {
        // Try common title selectors
        val selectors = listOf(
            ".video-title",
            ".movie-title",
            "h1.title",
            "h1",
            ".detail-title",
            "[class*='title']"
        )

        for (selector in selectors) {
            val element = document.selectFirst(selector)
            if (element != null && element.text().isNotBlank()) {
                return element.text().trim()
            }
        }

        return document.title()
    }

    private fun parseDescription(document: Document): String? {
        val selectors = listOf(
            ".video-desc",
            ".movie-desc",
            ".description",
            "[class*='desc']",
            ".summary"
        )

        for (selector in selectors) {
            val element = document.selectFirst(selector)
            if (element != null && element.text().isNotBlank()) {
                return element.text().trim()
            }
        }

        return null
    }

    private fun parsePlayUrl(document: Document): String? {
        // Try to find video player or play URL
        val selectors = listOf(
            "video[src]",
            "source[src]",
            "iframe[src]",
            ".player-wrap [data-src]",
            "[class*='player'] [src]",
            "script:containsData(player)"
        )

        for (selector in selectors) {
            val element = document.selectFirst(selector)
            if (element != null) {
                when {
                    element.tagName() == "video" || element.tagName() == "source" -> {
                        val src = element.attr("src")
                        if (src.isNotBlank()) return src
                    }
                    element.tagName() == "iframe" -> {
                        val src = element.attr("src")
                        if (src.isNotBlank() && (src.contains("player") || src.contains("video"))) {
                            return src
                        }
                    }
                    element.hasAttr("data-src") -> {
                        return element.attr("data-src")
                    }
                }
            }
        }

        // Try to extract from JavaScript
        val scriptText = document.select("script").eachText().joinToString("\n")
        val playUrlPattern = Regex("""https?://[^"'\s]+\.(mp4|m3u8|flv|webm)[^"'\s]*""")
        val match = playUrlPattern.find(scriptText)
        return match?.value
    }

    private fun parseThumbnail(document: Document): String? {
        val selectors = listOf(
            ".video-thumbnail img",
            ".movie-cover img",
            ".cover-img",
            "[class*='thumbnail'] img",
            "[class*='cover'] img",
            "meta[property='og:image']"
        )

        for (selector in selectors) {
            val element = document.selectFirst(selector)
            if (element != null) {
                val src = when (element.tagName()) {
                    "meta" -> element.attr("content")
                    else -> element.attr("src") ?: element.attr("data-src")
                }
                if (src.isNotBlank()) return src
            }
        }

        return null
    }

    private fun extractTitle(element: Element): String {
        val titleElement = element.selectFirst("[title], .title, .name, h1, h2, h3")
        return titleElement?.attr("title")?.trim()
            ?: titleElement?.text()?.trim()
            ?: element.text().trim().take(100)
    }

    private fun extractThumbnail(element: Element): String? {
        val imgElement = element.selectFirst("img[src], img[data-src]")
        return imgElement?.attr("src")
            ?: imgElement?.attr("data-src")
            ?: element.selectFirst("[style*='background']")?.attr("style")
                ?.let { extractUrlFromStyle(it) }
    }

    private fun extractDuration(element: Element): Long? {
        val durationText = element.selectFirst(".duration, .time, [class*='duration']")?.text()
            ?: element.selectFirst("[class*='time']")?.text()

        return durationText?.let { parseDuration(it) }
    }

    private fun extractDescription(element: Element): String? {
        return element.selectFirst(".desc, .description, [class*='desc']")?.text()?.trim()
    }

    private fun extractCategory(element: Element): String? {
        return element.selectFirst(".category, [class*='category'], .tag, [class*='tag']")?.text()?.trim()
    }

    private fun extractCurrentPage(document: Document): Int {
        val activePage = document.selectFirst(".pagination .active, .page-item.active, [class*='current']")
            ?.text() ?: "1"
        return activePage.toIntOrNull() ?: 1
    }

    private fun extractTotalPages(document: Document): Int {
        val pageElements = document.select(".pagination a, .page-item a, [class*='page'] a")
        val lastPage = pageElements.lastOrNull()?.text() ?: "1"
        return lastPage.toIntOrNull() ?: 1
    }

    private fun extractTotalItems(document: Document): Int {
        val infoText = document.selectFirst(".pagination-info, .page-info, [class*='total']")?.text()
            ?: return 0
        val match = Regex("""(\d+)""").find(infoText)
        return match?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    private fun parseDuration(durationText: String): Long? {
        return try {
            val parts = durationText.split(":")
            when (parts.size) {
                1 -> parts[0].toLongOrNull()?.times(1000)
                2 -> {
                    val minutes = parts[0].toLongOrNull() ?: return null
                    val seconds = parts[1].toLongOrNull() ?: return null
                    (minutes * 60 + seconds) * 1000
                }
                3 -> {
                    val hours = parts[0].toLongOrNull() ?: return null
                    val minutes = parts[1].toLongOrNull() ?: return null
                    val seconds = parts[2].toLongOrNull() ?: return null
                    (hours * 3600 + minutes * 60 + seconds) * 1000
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun extractUrlFromStyle(style: String): String? {
        val match = Regex("""url\(['"]?([^'")]+)['"]?\)""").find(style)
        return match?.groupValues?.get(1)
    }

    private fun isValidVideoUrl(url: String): Boolean {
        return url.contains("meowtv") ||
                url.startsWith("http://") ||
                url.startsWith("https://")
    }

    private fun generateVideoId(url: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(url.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
