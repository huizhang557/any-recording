package com.example.any_recording.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import com.example.any_recording.ui.common.AppIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextValidator
import kotlinx.coroutines.launch

internal const val FULL_SCREEN_IMAGE_MAX_SCALE = 4f
internal const val FULL_SCREEN_IMAGE_DOUBLE_TAP_SCALE = 2f

/** The detail viewer input: local-only, first occurrence wins, and the editor's image limit applies. */
fun detailViewerImageUris(embeddedUris: List<String>, attachmentUris: List<String>): List<String> =
    (embeddedUris + attachmentUris)
        .map(String::trim)
        .filter(RichTextValidator::isSafeImageUri)
        .distinct()
        .take(RichTextDocument.MAX_IMAGES)

fun initialViewerPage(imageUris: List<String>, clickedUri: String): Int =
    imageUris.indexOf(clickedUri).takeIf { it >= 0 } ?: 0

fun nextViewerScale(currentScale: Float): Float =
    if (currentScale > 1f) 1f else FULL_SCREEN_IMAGE_DOUBLE_TAP_SCALE

fun limitedViewerScale(scale: Float): Float = scale.coerceIn(1f, FULL_SCREEN_IMAGE_MAX_SCALE)

fun limitedViewerOffset(offset: Float, scale: Float, viewportSize: Float): Float =
    offset.coerceIn(-((scale - 1f) * viewportSize / 2f), (scale - 1f) * viewportSize / 2f)

@Composable
fun FullScreenImageViewer(imageUris: List<String>, initialPage: Int, onDismiss: () -> Unit) {
    if (imageUris.isEmpty()) return
    val safeInitialPage = initialPage.coerceIn(0, imageUris.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitialPage, pageCount = { imageUris.size })
    val coroutineScope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = true
            ) { page ->
                ZoomableLocalImage(imageUris[page], onTapBlank = onDismiss)
            }
            Text(
                text = "${pagerState.currentPage + 1}/${imageUris.size}",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.TopCenter).padding(20.dp)
            )
            AppIconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp)
            ) { Icon(Icons.Default.Close, contentDescription = "关闭图片查看器", tint = Color.White) }
            if (imageUris.size > 1) {
                AppIconButton(
                    onClick = { if (pagerState.currentPage > 0) coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                    enabled = pagerState.currentPage > 0,
                    modifier = Modifier.align(Alignment.CenterStart).size(56.dp)
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "上一张图片", tint = Color.White) }
                AppIconButton(
                    onClick = { if (pagerState.currentPage < imageUris.lastIndex) coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    enabled = pagerState.currentPage < imageUris.lastIndex,
                    modifier = Modifier.align(Alignment.CenterEnd).size(56.dp)
                ) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "下一张图片", tint = Color.White) }
            }
        }
    }
}

@Composable
private fun ZoomableLocalImage(imageUri: String, onTapBlank: () -> Unit) {
    val context = LocalContext.current
    val bitmap = remember(imageUri) { decodeSampledLocalImage(context, imageUri) }
    var scale by remember(imageUri) { mutableFloatStateOf(1f) }
    var offsetX by remember(imageUri) { mutableFloatStateOf(0f) }
    var offsetY by remember(imageUri) { mutableFloatStateOf(0f) }
    var viewportSize by remember(imageUri) { mutableStateOf(IntSize.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = limitedViewerScale(scale * zoomChange)
        scale = nextScale
        offsetX = limitedViewerOffset(offsetX + panChange.x, nextScale, viewportSize.width.toFloat())
        offsetY = limitedViewerOffset(offsetY + panChange.y, nextScale, viewportSize.height.toFloat())
    }
    val zoomModifier = if (scale > 1f) {
        Modifier.transformable(transformState).pointerInput(imageUri, scale) {
            detectTapGestures(onDoubleTap = {
                scale = nextViewerScale(scale)
                if (scale == 1f) { offsetX = 0f; offsetY = 0f }
            })
        }
    } else {
        // At 1x this surface deliberately does not consume horizontal drags: HorizontalPager owns paging.
        Modifier.pointerInput(imageUri) {
            detectTapGestures(onTap = { onTapBlank() }, onDoubleTap = {
                scale = FULL_SCREEN_IMAGE_DOUBLE_TAP_SCALE
            })
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().clipToBounds().onSizeChanged { viewportSize = it }.then(zoomModifier),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap == null) Text("图片加载失败，仍可左右切换", color = Color.White, style = MaterialTheme.typography.bodyLarge)
        else Image(bitmap, "便签大图，双击缩放，单击关闭", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offsetX
            translationY = offsetY
        })
    }
}
