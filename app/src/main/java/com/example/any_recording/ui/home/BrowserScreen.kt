package com.example.any_recording.ui.home

import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.viewinterop.AndroidView

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(url: String, onBack: () -> Unit) {
    var currentUrl by remember { mutableStateOf(browserUrlState(url, url)) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    fun refreshNavigationState(view: WebView?) {
        canGoBack = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
    }
    LaunchedEffect(url, webView) {
        refreshNavigationState(webView)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentUrl, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { webView?.goBack(); refreshNavigationState(webView) }, enabled = canGoBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "网页后退")
                    }
                    IconButton(onClick = { webView?.goForward(); refreshNavigationState(webView) }, enabled = canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, "网页前进")
                    }
                    IconButton(onClick = { webView?.reload() }, enabled = webView != null) {
                        Icon(Icons.Default.Refresh, "刷新网页")
                    }
                }
            )
        }
    ) { padding ->
        AndroidView(modifier = Modifier.fillMaxSize().padding(padding), factory = { context ->
            WebView(context).apply {
                    webView = this
                    settings.javaScriptEnabled = false

                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                settings.setSupportMultipleWindows(false)
                settings.setSupportZoom(true)
                webViewClient = object : WebViewClient() {
                    private val origin = Uri.parse(url).host
                    override fun onPageStarted(view: WebView, pageUrl: String?, favicon: android.graphics.Bitmap?) {
                        currentUrl = browserUrlState(pageUrl, currentUrl)
                        refreshNavigationState(view)
                    }
                    override fun onPageFinished(view: WebView, pageUrl: String?) {
                        currentUrl = browserUrlState(pageUrl, currentUrl)
                        refreshNavigationState(view)
                    }
                    override fun doUpdateVisitedHistory(view: WebView, pageUrl: String?, isReload: Boolean) {
                        currentUrl = browserUrlState(pageUrl, currentUrl)
                        refreshNavigationState(view)
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val target = request.url
                        if (target.scheme !in setOf("http", "https") || target.host != origin) {
                            return true
                        }
                        return false
                    }
                }
                loadUrl(url)
            }
        }, update = { view ->
            if (view.url != url && isHttpUrl(url)) view.loadUrl(url)
            webView = view
            refreshNavigationState(view)
        })
    }
}
