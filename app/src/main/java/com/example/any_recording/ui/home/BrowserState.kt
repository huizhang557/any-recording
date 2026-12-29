package com.example.any_recording.ui.home

private val httpUrlPattern = Regex("^https?://[^\\s/]+(?:/.*)?$", RegexOption.IGNORE_CASE)

fun browserUrlState(pageUrl: String?, fallback: String): String {
    val candidate = pageUrl?.trim().orEmpty()
    return if (isHttpUrl(candidate)) candidate else fallback
}

fun isHttpUrl(value: String): Boolean = httpUrlPattern.matches(value.trim())
