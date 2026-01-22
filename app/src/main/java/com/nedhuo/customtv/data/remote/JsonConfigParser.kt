package com.nedhuo.customtv.data.remote

import android.util.Base64
import com.google.gson.Gson
import com.nedhuo.customtv.data.remote.model.TvBoxConfigDto
import com.nedhuo.customtv.domain.model.VideoSource
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exception thrown when JSON config parsing fails
 */
class JsonConfigException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Parser for TVBox style JSON configuration
 */
@Singleton
class JsonConfigParser @Inject constructor() {

    private val gson = Gson()

    /**
     * Parse TVBox JSON configuration
     */
    fun parseConfig(json: String): List<VideoSource> {
        try {
            val config = gson.fromJson(json, TvBoxConfigDto::class.java)
            return config.sites.map { site ->
                // Map TVBox site to VideoSource
                // Note: We're mapping the site's 'api' or 'ext' to baseUrl depending on type
                // For simplified implementation, we'll store the original API/Ext in baseUrl 
                // and might need to handle it differently later based on type
                
                val sourceUrl = if (!site.ext.isNullOrBlank()) {
                    resolveExt(site.ext) ?: if (site.api.startsWith("http")) site.api else site.api
                } else if (site.api.startsWith("http")) {
                    site.api
                } else {
                    // Fallback or relative path
                    site.api
                }

                VideoSource(
                    id = site.key,
                    tvBoxSourceId = "default",
                    name = site.name,
                    baseUrl = sourceUrl,
                    isEnabled = true,
                    priority = 0,
                    // Store extra info in description or other fields if available
                    // For now VideoSource is simple
                )
            }
        } catch (e: Exception) {
            throw JsonConfigException("Failed to parse JSON config", e)
        }
    }

    private fun resolveExt(ext: String): String? {
        if (ext.startsWith("http")) return ext

        // Try to decode Base64 if it's not a plain URL
        // Some TVBox configs use Base64 encoded ext, sometimes with a 1-char prefix
        try {
            // Strategy 1: Try decoding skipping the first character (common obfuscation)
            if (ext.length > 1) {
                try {
                    val decoded = String(Base64.decode(ext.substring(1), Base64.DEFAULT))
                    if (decoded.startsWith("http")) return decoded
                } catch (e: Exception) {
                    // Ignore and try next strategy
                }
            }

            // Strategy 2: Try decoding the whole string
            try {
                val decoded = String(Base64.decode(ext, Base64.DEFAULT))
                if (decoded.startsWith("http")) return decoded
            } catch (e: Exception) {
                // Ignore
            }
        } catch (e: Exception) {
            // General failure
        }
        
        return null
    }
    
    /**
     * Check if the content looks like a JSON configuration
     */
    fun isJsonConfig(content: String): Boolean {
        val trimmed = content.trim()
        return trimmed.startsWith("{") && trimmed.endsWith("}") && trimmed.contains("\"sites\"")
    }
}
