package com.example.any_recording.ui.home

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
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
import com.example.any_recording.ui.common.AppIconButton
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
fun QrShareDialog(encoded: String, maxImports: Int, onDismiss: () -> Unit) {
    val bitmapResult = remember(encoded) { runCatching { generateQrBitmap(encoded, 900) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("便签二维码") },
        text = { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            bitmapResult.getOrNull()?.let { Image(it.asImageBitmap(), "包含完整便签内容的二维码", Modifier.size(280.dp)) }
            Text(bitmapResult.exceptionOrNull()?.message ?: "二维码包含完整便签和访问锁校验信息；图片不会传输。每台接收设备最多可成功导入 $maxImports 次，请只向可信的人展示。", style = MaterialTheme.typography.bodySmall, color = bitmapResult.exceptionOrNull()?.let { MaterialTheme.colorScheme.error } ?: MaterialTheme.colorScheme.onSurface)
        } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerScreen(
    onBack: () -> Unit,
    onDetected: (String) -> Unit,
    onInvalid: (String) -> Unit,
    title: String = "扫一扫",
    hint: String = "仅识别随手记便签二维码"
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val consumed = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val cameraProvider = remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val scanner = BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())
        val listener = Runnable {
            val provider = runCatching { providerFuture.get() }.getOrNull()
            if (provider == null) {
                onInvalid("相机初始化失败，请重试")
                return@Runnable
            }
            cameraProvider.value = provider
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { proxy ->
                val mediaImage = proxy.image
                if (mediaImage == null || consumed.get()) {
                    proxy.close()
                    return@setAnalyzer
                }
                scanner.process(InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees))
                    .addOnSuccessListener { codes ->
                        val raw = codes.firstOrNull()?.rawValue?.takeIf { it.isNotBlank() }
                        if (raw != null && consumed.compareAndSet(false, true)) {
                            analysis.clearAnalyzer()
                            runCatching { provider.unbindAll() }
                            onDetected(raw)
                        }
                    }
                    .addOnFailureListener {
                        if (consumed.compareAndSet(false, true)) onInvalid("无法识别二维码，请重试")
                    }
                    .addOnCompleteListener { proxy.close() }
            }
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }.onFailure {
                if (consumed.compareAndSet(false, true)) onInvalid("相机初始化失败：${it.message ?: "请检查相机权限"}")
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            consumed.set(true)
            runCatching { cameraProvider.value?.unbindAll() }
            scanner.close()
            executor.shutdownNow()
        }
    }
    Scaffold(topBar = { TopAppBar(title = { Text(title) }, navigationIcon = { AppIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "关闭扫码") } }) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { AndroidView({ previewView }, Modifier.fillMaxSize()); Text(hint, Modifier.align(Alignment.BottomCenter).padding(24.dp), color = androidx.compose.ui.graphics.Color.White) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrImportPreviewScreen(payload: AppNoteQrPayload, usedImports: Int, remainingImports: Int, onBack: () -> Unit, onImport: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("导入预览") }, navigationIcon = { AppIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "取消导入") } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(payload.title.ifBlank { "无标题便签" }, style = MaterialTheme.typography.titleLarge)
                Text(payload.note.take(500).ifBlank { "（无正文）" })
                Text("文件夹：${payload.folderName ?: "未分类"}")
                Text("自定义字段：${payload.fields.size} 项（含敏感字段 ${payload.fields.count { it.sensitive }} 项）")
                Text(if (payload.locked) "记录访问锁将保留" else "记录未加锁")
            } }
            Text("警告：二维码包含完整便签、敏感字段和访问锁校验信息。导入不会包含图片。若同名文件夹不存在，将创建普通未加锁文件夹；文件夹访问锁不会迁移。", color = MaterialTheme.colorScheme.error)
            Text("本机已成功导入 $usedImports / ${payload.maxImports} 次，剩余 $remainingImports 次。此限制仅对当前设备生效；二维码复制到其他设备无法同步计数。", color = if (remainingImports > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
            if (remainingImports == 0) Text("当前设备对此二维码的导入次数已达上限，无法继续导入。", color = MaterialTheme.colorScheme.error)
            Button(onClick = onImport, enabled = remainingImports > 0, modifier = Modifier.fillMaxWidth()) { Text("确认导入") }
        }
    }
}

@Composable
fun BillQrShareDialog(encoded: String, maxImports: Int, onDismiss: () -> Unit) {
    val bitmap = remember(encoded) { generateQrBitmap(encoded, 900) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("账单二维码") }, text = { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) { Image(bitmap.asImageBitmap(), "账单二维码", Modifier.size(280.dp)); Text("二维码包含账单金额、日期、分类和备注，不包含本机 ID 或便签锁信息。每台接收设备最多可成功导入 $maxImports 次。", style = MaterialTheme.typography.bodySmall) } }, confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillQrImportPreviewScreen(payload: com.example.any_recording.data.AppBillQrPayload, usedImports: Int, remainingImports: Int, onBack: () -> Unit, onImport: () -> Unit, importing: Boolean = false) {
    Scaffold(topBar = { TopAppBar(title = { Text("账单导入预览") }, navigationIcon = { AppIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "取消导入") } }) }) { padding -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(if (payload.type == com.example.any_recording.data.BillType.INCOME) "收入" else "支出", style = MaterialTheme.typography.titleLarge); Text(com.example.any_recording.data.BillingCalculator.formatAmount(payload.amountMinor)); Text("日期：${com.example.any_recording.data.BillingCalculator.dayLabel(payload.occurredAt)}"); Text("分类：${payload.categoryName ?: "未分类"}"); Text(payload.note.ifBlank { "（无备注）" }) } }; Text("确认后将导入账单；同类型同名分类会复用，否则创建普通用户分类。", color = MaterialTheme.colorScheme.onSurfaceVariant); Text("本机已成功导入 $usedImports / ${payload.maxImports} 次，剩余 $remainingImports 次。此限制仅对当前设备生效，无法同步到其他设备。", color = if (remainingImports > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error); if (remainingImports == 0) Text("当前设备对此二维码的导入次数已达上限，无法继续导入。", color = MaterialTheme.colorScheme.error); Button(onClick = onImport, enabled = remainingImports > 0 && !importing, modifier = Modifier.fillMaxWidth()) { Text(if (importing) "处理中…" else "确认导入") } } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillBundleQrImportPreviewScreen(payload: com.example.any_recording.data.BillBundleQrPayload, usedImports: Int, remainingImports: Int, onBack: () -> Unit, onImport: () -> Unit, importing: Boolean = false) {
    val totals = payload.totals
    Scaffold(topBar = { TopAppBar(title = { Text("账单集合导入预览") }, navigationIcon = { AppIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "取消导入") } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("${payload.periodLabel} · ${payload.bills.size} 条账单", style = MaterialTheme.typography.titleLarge); Text("收入 ${com.example.any_recording.data.BillingCalculator.formatAmount(totals.incomeMinor)}"); Text("支出 ${com.example.any_recording.data.BillingCalculator.formatAmount(totals.expenseMinor)}"); Text("净额 ${com.example.any_recording.data.BillingCalculator.formatAmount(totals.netMinor)}") } }
            Text("确认后将按类型和分类名称复用或创建分类，二维码不包含本机 ID。图片/二维码受单码大小限制。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("本机已成功导入 $usedImports / ${payload.maxImports} 次，剩余 $remainingImports 次。", color = if (remainingImports > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
            Button(onClick = onImport, enabled = remainingImports > 0 && !importing, modifier = Modifier.fillMaxWidth()) { Text(if (importing) "处理中…" else "确认导入全部账单") }
        }
    }
}

@Composable
fun BillBundleQrShareDialog(encoded: String, payload: com.example.any_recording.data.BillBundleQrPayload, onDismiss: () -> Unit) {
    val bitmap = remember(encoded) { runCatching { generateQrBitmap(encoded, 900) } }
    val totals = payload.totals
    AlertDialog(onDismissRequest = onDismiss, title = { Text("账单集合二维码") }, text = { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) { bitmap.getOrNull()?.let { Image(it.asImageBitmap(), "账单集合二维码", Modifier.size(280.dp)) }; Text("${payload.periodLabel} · ${payload.bills.size} 条"); Text("收入 ${com.example.any_recording.data.BillingCalculator.formatAmount(totals.incomeMinor)}，支出 ${com.example.any_recording.data.BillingCalculator.formatAmount(totals.expenseMinor)}，净额 ${com.example.any_recording.data.BillingCalculator.formatAmount(totals.netMinor)}"); Text(bitmap.exceptionOrNull()?.message ?: "每台设备最多成功导入 ${payload.maxImports} 次；二维码内容过长时无法生成单码。", style = MaterialTheme.typography.bodySmall, color = bitmap.exceptionOrNull()?.let { MaterialTheme.colorScheme.error } ?: MaterialTheme.colorScheme.onSurfaceVariant) } }, confirmButton = { TextButton(onDismiss) { Text("关闭") } })
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkdownZipImportPreviewScreen(preview: com.example.any_recording.data.MarkdownZipImportPreview, onBack: () -> Unit, onImport: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("Markdown ZIP 导入预览") }, navigationIcon = { AppIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "取消导入") } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(preview.title.ifBlank { "无标题便签" }, style = MaterialTheme.typography.titleLarge)
                Text(preview.summary.ifBlank { "（无正文）" })
                Text("图片：${preview.images.size} 张，共 ${preview.totalImageBytes / 1024} KB")
            } }
            Text("文件已完整校验，确认后才会复制图片并创建新便签。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("确认导入") }
        }
    }
}

private fun generateQrBitmap(content: String, size: Int): Bitmap {
    require(content.length <= 8_000) { "便签内容过长，无法使用单个二维码分享" }
    val matrix: BitMatrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    return Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565).apply {
        for (y in 0 until size) for (x in 0 until size) setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
    }
}
