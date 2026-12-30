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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val RELEASES_API_URL = "https://api.github.com/repos/huizhang557/any-recording/releases/latest"
private const val GITHUB_RELEASE_HOST = "github.com"
private const val GITHUB_RELEASE_PATH_PREFIX = "/huizhang557/any-recording/releases/"
private const val MAX_RESPONSE_BYTES = 1_000_000

/** A release returned by the fixed GitHub Releases endpoint. */
data class VersionRelease(
    val latestVersion: String,
    val title: String,
    val body: String,
    val htmlUrl: String?,
    val publishedAt: String?
)

sealed interface VersionCheckState {
    data object Idle : VersionCheckState
    data object Checking : VersionCheckState
    data class Available(val currentVersion: String, val release: VersionRelease) : VersionCheckState
    data class UpToDate(val currentVersion: String) : VersionCheckState
    data class Failed(val currentVersion: String, val message: String) : VersionCheckState
}

/** Numeric semantic-ish version used only for safe comparison of release tags. */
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
            val parts = match.groupValues.drop(1).take(3).mapNotNull { it.takeIf(String::isNotEmpty)?.toIntOrNull() }
            return if (parts.isEmpty()) null else AppVersion(parts)
        }
    }
}

fun normalizeVersionTag(value: String): String? = AppVersion.parse(value)?.toString()

fun isSafeGitHubReleaseUrl(value: String?): Boolean {
    val uri = runCatching { java.net.URI(value?.trim().orEmpty()) }.getOrNull() ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        uri.host.equals(GITHUB_RELEASE_HOST, ignoreCase = true) &&
        uri.path.orEmpty().startsWith(GITHUB_RELEASE_PATH_PREFIX)
}

fun parseLatestReleaseJson(payload: String): VersionRelease {
    val json = JSONObject(payload)
    val tagName = json.optString("tag_name").trim()
    val version = normalizeVersionTag(tagName) ?: throw IllegalArgumentException("GitHub 返回了无效版本号")
    return VersionRelease(
        latestVersion = version,
        title = json.optString("name").trim().ifBlank { tagName },
        body = json.optString("body").trim(),
        htmlUrl = json.optString("html_url").trim().takeIf(::isSafeGitHubReleaseUrl),
        publishedAt = json.optString("published_at").trim().takeIf(String::isNotBlank)
    )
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

class VersionUpdateRepository {
    suspend fun fetchLatestRelease(): VersionRelease = withContext(Dispatchers.IO) {
        val connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "AnyRecording-Android")
        }
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) throw IllegalStateException("GitHub 返回 HTTP $responseCode")
            val payload = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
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
            parseLatestReleaseJson(payload)
        } finally {
            connection.disconnect()
        }
    }
}

class VersionCheckViewModel(
    private val repository: VersionUpdateRepository = VersionUpdateRepository()
) : ViewModel() {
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

    fun retry() {
        if (_state.value is VersionCheckState.Checking) return
        check()
    }

    private fun check() {
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            _state.value = VersionCheckState.Checking
            runCatching { repository.fetchLatestRelease() }
                .onSuccess { _state.value = stateForRelease(currentVersion, it) }
                .onFailure { exception -> _state.value = VersionCheckState.Failed(currentVersion, exception.message ?: "暂时无法检查更新") }
        }
    }

    override fun onCleared() {
        checkJob?.cancel()
        super.onCleared()
    }
}

@Suppress("UNUSED_PARAMETER")
fun versionUpdateContextMarker(context: Context) = context
