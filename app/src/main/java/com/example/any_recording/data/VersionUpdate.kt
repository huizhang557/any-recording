package com.example.any_recording.data

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

private const val RELEASES_API_URL = "https://api.github.com/repos/huizhang557/any-recording/releases/latest"
private const val RELEASES_LIST_API_URL = "https://api.github.com/repos/huizhang557/any-recording/releases"
private const val GITHUB_RELEASE_HOST = "github.com"
private const val GITHUB_RELEASE_PATH_PREFIX = "/huizhang557/any-recording/releases/"
private const val MAX_RESPONSE_BYTES = 1_000_000
private const val CONNECTIVITY_TIMEOUT_MS = 9_000

/** A published GitHub release and its APK assets. */
data class VersionRelease(
    val latestVersion: String,
    val title: String,
    val body: String,
    val htmlUrl: String?,
    val publishedAt: String?,
    val isPreRelease: Boolean = false,
    val apkUrl: String? = null,
    val apkSizeBytes: Long? = null
)

sealed interface VersionCheckState {
    data object Idle : VersionCheckState
    data object Checking : VersionCheckState
    data class Available(val currentVersion: String, val release: VersionRelease) : VersionCheckState
    data class UpToDate(val currentVersion: String) : VersionCheckState
    data class Failed(val currentVersion: String, val message: String) : VersionCheckState
}

data class VersionReleaseList(val releases: List<VersionRelease>)

data class AppVersion private constructor(val parts: List<Int>) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int = parts.zip(other.parts)
        .firstOrNull { it.first != it.second }
        ?.let { it.first.compareTo(it.second) }
        ?: parts.size.compareTo(other.parts.size)

    override fun toString(): String = parts.joinToString(".")

    companion object {
        private val pattern = Regex("^v?(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?(?:[-+].*)?$", RegexOption.IGNORE_CASE)

        fun parse(value: String): AppVersion? {
            val match = pattern.matchEntire(value.trim()) ?: return null
            val parts = match.groupValues.drop(1).take(3)
                .mapNotNull { it.takeIf(String::isNotEmpty)?.toIntOrNull() }
            return parts.takeIf { it.isNotEmpty() }?.let(::AppVersion)
        }
    }
}

fun normalizeVersionTag(value: String): String? = AppVersion.parse(value)?.toString()

fun isSafeGitHubReleaseUrl(value: String?): Boolean {
    val uri = runCatching { URI(value?.trim().orEmpty()) }.getOrNull() ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        uri.host.equals(GITHUB_RELEASE_HOST, ignoreCase = true) &&
        uri.path.orEmpty().startsWith(GITHUB_RELEASE_PATH_PREFIX)
}

/** Only GitHub's HTTPS hosts may receive a manually followed asset redirect. */
fun isSafeGitHubRedirectUrl(value: String?): Boolean {
    val uri = runCatching { URI(value?.trim().orEmpty()) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    val allowed = host == "github.com" || host == "api.github.com" ||
        host == "githubusercontent.com" || host.endsWith(".githubusercontent.com")
    return uri.isAbsolute && uri.scheme.equals("https", ignoreCase = true) && allowed
}

fun isSuccessfulHttpStatus(code: Int): Boolean = code in 200..299
fun isRedirectHttpStatus(code: Int): Boolean = code in 301..308

private fun parseApkAsset(json: JSONObject): Pair<String, Long?>? {
    val assets = json.optJSONArray("assets") ?: return null
    for (index in 0 until assets.length()) {
        val asset = assets.optJSONObject(index) ?: continue
        val name = asset.optString("name").trim()
        val url = asset.optString("browser_download_url").trim()
        if (name.endsWith(".apk", ignoreCase = true) && isSafeGitHubReleaseUrl(url)) {
            return url to asset.optLong("size").takeIf { it >= 0L }
        }
    }
    return null
}

private fun parseRelease(json: JSONObject): VersionRelease? {
    if (json.optBoolean("draft", false)) return null
    val tagName = json.optString("tag_name").trim()
    val version = normalizeVersionTag(tagName) ?: return null
    val asset = parseApkAsset(json)
    return VersionRelease(
        latestVersion = version,
        title = json.optString("name").trim().ifBlank { tagName },
        body = json.optString("body").trim(),
        htmlUrl = json.optString("html_url").trim().takeIf(::isSafeGitHubReleaseUrl),
        publishedAt = json.optString("published_at").trim().takeIf(String::isNotBlank),
        isPreRelease = json.optBoolean("prerelease", false),
        apkUrl = asset?.first,
        apkSizeBytes = asset?.second
    )
}

fun parseLatestReleaseJson(payload: String): VersionRelease =
    parseRelease(JSONObject(payload)) ?: throw IllegalArgumentException("GitHub 返回了无效 Release")

fun parseReleaseListJson(payload: String): List<VersionRelease> {
    val array = JSONArray(payload)
    return buildList {
        for (index in 0 until array.length()) parseRelease(array.optJSONObject(index))?.let(::add)
    }.sortedWith(compareByDescending<VersionRelease> { AppVersion.parse(it.latestVersion) }.thenByDescending { it.publishedAt.orEmpty() })
}

fun stateForRelease(currentVersion: String, release: VersionRelease): VersionCheckState {
    val current = AppVersion.parse(currentVersion)
    val latest = AppVersion.parse(release.latestVersion)
    return when {
        current == null || latest == null -> VersionCheckState.Failed(currentVersion, "版本号格式无效")
        latest > current -> VersionCheckState.Available(currentVersion, release)
        else -> VersionCheckState.UpToDate(currentVersion)
    }
}

sealed interface ConnectivityState {
    data object Idle : ConnectivityState
    data object Testing : ConnectivityState
    data class Available(val latencyMs: Long) : ConnectivityState
    data class Unavailable(val reason: String, val latencyMs: Long?) : ConnectivityState
}

data class ConnectivityResult(val available: Boolean, val latencyMs: Long, val reason: String? = null)

fun connectivityResultForResponse(responseCode: Int, latencyMs: Long): ConnectivityResult =
    if (isSuccessfulHttpStatus(responseCode)) ConnectivityResult(true, latencyMs)
    else ConnectivityResult(false, latencyMs, "GitHub 返回 HTTP $responseCode")

/** Tests only the fixed GitHub API endpoint and never sends user data. */
class VersionConnectivityChecker(
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) {
    suspend fun check(): ConnectivityResult = withContext(Dispatchers.IO) {
        val started = System.nanoTime()
        val connection = connectionFactory(URL(RELEASES_API_URL)).apply {
            connectTimeout = CONNECTIVITY_TIMEOUT_MS
            readTimeout = CONNECTIVITY_TIMEOUT_MS
            requestMethod = "HEAD"
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "AnyRecording-Android")
        }
        try {
            val code = connection.responseCode
            val latency = (System.nanoTime() - started) / 1_000_000L
            connectivityResultForResponse(code, latency)
        } catch (exception: Exception) {
            val latency = (System.nanoTime() - started) / 1_000_000L
            ConnectivityResult(false, latency, "GitHub 暂时无法访问/网络不可用")
        } finally {
            connection.disconnect()
        }
    }
}

class VersionUpdateRepository {
    suspend fun fetchLatestRelease(): VersionRelease = withContext(Dispatchers.IO) { parseLatestReleaseJson(fetchText(RELEASES_API_URL)) }
    suspend fun fetchReleases(): VersionReleaseList = withContext(Dispatchers.IO) { VersionReleaseList(parseReleaseListJson(fetchText(RELEASES_LIST_API_URL))) }

    private fun fetchText(endpoint: String): String {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            requestMethod = "GET"
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "AnyRecording-Android")
        }
        return try {
            if (!isSuccessfulHttpStatus(connection.responseCode)) throw IllegalStateException("GitHub 返回 HTTP ${connection.responseCode}")
            connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_RESPONSE_BYTES) throw IllegalStateException("更新响应过大")
                    output.write(buffer, 0, count)
                }
                output.toByteArray().toString(Charsets.UTF_8)
            }
        } finally { connection.disconnect() }
    }
}

class VersionCheckViewModel(private val repository: VersionUpdateRepository = VersionUpdateRepository()) : ViewModel() {
    private val currentVersion = com.example.any_recording.BuildConfig.VERSION_NAME
    private val _state = MutableStateFlow<VersionCheckState>(VersionCheckState.Idle)
    val state: StateFlow<VersionCheckState> = _state.asStateFlow()
    private var checkJob: Job? = null
    private var lastEnterToken: Long? = null

    fun checkOnEnter(enterToken: Long) {
        if (lastEnterToken == enterToken) return
        lastEnterToken = enterToken
        check()
    }

    fun retry() { if (_state.value !is VersionCheckState.Checking) check() }

    private fun check() {
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            _state.value = VersionCheckState.Checking
            runCatching { repository.fetchLatestRelease() }
                .onSuccess { _state.value = stateForRelease(currentVersion, it) }
                .onFailure { exception -> _state.value = VersionCheckState.Failed(currentVersion, exception.message ?: "暂时无法检查更新") }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
fun versionUpdateContextMarker(context: Context) = context
