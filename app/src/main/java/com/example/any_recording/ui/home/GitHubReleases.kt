package com.example.any_recording.ui.home

import android.content.Context
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class GitHubRelease(val name: String, val body: String, val htmlUrl: String, val publishedAt: String)
data class ReleaseFeed(val releases: List<GitHubRelease>, val fromCache: Boolean, val error: String? = null)

object GitHubReleases {
    private const val API_URL = "https://api.github.com/repos/huizhang557/any-recording/releases"
    private const val PREFS = "github_releases_cache"
    private const val CACHE_KEY = "payload"
    private const val MAX_RESPONSE_BYTES = 1_000_000

    suspend fun load(context: Context): ReleaseFeed = withContext(Dispatchers.IO) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cached = preferences.getString(CACHE_KEY, null)
        try {
            val connection = URL(API_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "AnyRecording-Android")
            val payload = try {
                if (connection.responseCode !in 200..299) error("GitHub 返回 HTTP ${connection.responseCode}")
                connection.inputStream.use { stream ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8_192)
                    var total = 0
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_RESPONSE_BYTES) { "更新日志响应过大" }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray().toString(Charsets.UTF_8)
                }
            } finally {
                connection.disconnect()
            }
            val releases = parse(payload)
            preferences.edit().putString(CACHE_KEY, payload).apply()
            ReleaseFeed(releases, fromCache = false)
        } catch (exception: Exception) {
            val fallback = cached?.let { runCatching { parse(it) }.getOrNull() }
            if (fallback != null) ReleaseFeed(fallback, fromCache = true, error = exception.message ?: "暂时无法连接 GitHub")
            else ReleaseFeed(emptyList(), fromCache = false, error = exception.message ?: "暂时无法连接 GitHub")
        }
    }

    private fun parse(payload: String): List<GitHubRelease> {
        val array = JSONArray(payload)
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            GitHubRelease(
                name = item.optString("name").takeIf(String::isNotBlank) ?: item.optString("tag_name", "未命名版本"),
                body = item.optString("body").trim(),
                htmlUrl = item.optString("html_url"),
                publishedAt = item.optString("published_at")
            )
        }.filter { it.htmlUrl.startsWith("https://github.com/huizhang557/any-recording/releases/") }
    }
}
