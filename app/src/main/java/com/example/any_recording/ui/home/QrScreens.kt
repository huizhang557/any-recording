package com.example.any_recording.ui.home

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.any_recording.data.AppNoteQrPayload
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import java.util.concurrent.Executors

@Composable
fun QrShareDialog(encoded: String, onDismiss: () -> Unit) {
    val bitmap = remember(encoded) { generateQrBitmap(encoded, 900) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("便签二维码") },
        text = { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(bitmap.asImageBitmap(), "包含完整便签内容的二维码", Modifier.size(280.dp))
            Text("二维码包含完整便签和访问锁校验信息；图片不会传输。请只向可信的人展示。", style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerScreen(onBack: () -> Unit, onDetected: (String) -> Unit, onInvalid: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    var consumed by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val scanner = BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())
        val listener = Runnable {
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { proxy ->
                val mediaImage = proxy.image
                if (mediaImage == null || consumed) { proxy.close(); return@setAnalyzer }
                scanner.process(InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees))
                    .addOnSuccessListener { codes ->
                        val raw = codes.firstOrNull()?.rawValue
                        if (raw != null && !consumed) { consumed = true; analysis.clearAnalyzer(); onDetected(raw) }
                    }.addOnFailureListener { onInvalid("无法识别二维码，请重试") }.addOnCompleteListener { proxy.close() }
            }
            runCatching { provider.unbindAll(); provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis) }
                .onFailure { onInvalid("相机初始化失败：${it.message ?: "请检查相机权限"}") }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose { runCatching { providerFuture.get().unbindAll() }; scanner.close(); executor.shutdown() }
    }
    Scaffold(topBar = { TopAppBar(title = { Text("扫一扫") }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "关闭扫码") } }) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { AndroidView({ previewView }, Modifier.fillMaxSize()); Text("仅识别随手记便签二维码", Modifier.align(Alignment.BottomCenter).padding(24.dp), color = androidx.compose.ui.graphics.Color.White) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrImportPreviewScreen(payload: AppNoteQrPayload, onBack: () -> Unit, onImport: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("导入预览") }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "取消导入") } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(payload.title.ifBlank { "无标题便签" }, style = MaterialTheme.typography.titleLarge)
                Text(payload.note.take(500).ifBlank { "（无正文）" })
                Text("文件夹：${payload.folderName ?: "未分类"}")
                Text("自定义字段：${payload.fields.size} 项（含敏感字段 ${payload.fields.count { it.sensitive }} 项）")
                Text(if (payload.locked) "记录访问锁将保留" else "记录未加锁")
            } }
            Text("警告：二维码包含完整便签、敏感字段和访问锁校验信息。导入不会包含图片。若同名文件夹不存在，将创建普通未加锁文件夹；文件夹访问锁不会迁移。", color = MaterialTheme.colorScheme.error)
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("确认导入") }
        }
    }
}

private fun generateQrBitmap(content: String, size: Int): Bitmap {
    val matrix: BitMatrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    return Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565).apply {
        for (y in 0 until size) for (x in 0 until size) setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
    }
}
