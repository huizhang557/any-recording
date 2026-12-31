package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.BackupImportMode
import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.data.PUBLIC_BACKUP_DISPLAY_PATH

data class BackupNotice(val title: String, val message: String, val isError: Boolean)

fun backupSummaryText(snapshot: BackupSnapshot): String {
    val summary = snapshot.summary
    return "记录 ${summary.recordCount} 条、文件夹 ${summary.folderCount} 个、字段 ${summary.fieldCount} 个、账单 ${summary.billCount} 条、账单分类 ${summary.categoryCount} 个"
}



private enum class BackupExportMode { ENCRYPTED, PLAIN_JSON }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    preview: BackupSnapshot?,
    onCreateEncryptedBackup: (String, Boolean) -> Unit,
    onCreatePlainBackup: () -> Unit,
    onOpenBackup: (String?) -> Unit,
    onImport: (BackupImportMode) -> Unit,
    onBack: () -> Unit,
    backupLocation: String = PUBLIC_BACKUP_DISPLAY_PATH,
    backupStatus: BackupNotice? = null,
    onDismissBackupStatus: () -> Unit = {}
) {
    var exportMode by rememberSaveable { mutableStateOf(BackupExportMode.ENCRYPTED) }
    var exportPassword by rememberSaveable { mutableStateOf("") }
    var exportConfirm by rememberSaveable { mutableStateOf("") }
    var importPassword by rememberSaveable { mutableStateOf("") }
    var includeImages by rememberSaveable { mutableStateOf(false) }
    var importMode by rememberSaveable { mutableStateOf<BackupImportMode?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("备份与恢复") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val clipboard = LocalClipboardManager.current
            Text("备份保存位置")
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(backupLocation, Modifier.weight(1f))
                IconButton(onClick = { clipboard.setText(AnnotatedString(backupLocation)) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "复制备份保存路径")
                }
            }
            backupStatus?.let { notice ->
                AlertDialog(
                    onDismissRequest = onDismissBackupStatus,
                    title = { Text(notice.title) },
                    text = { Text(notice.message) },
                    confirmButton = { TextButton(onClick = onDismissBackupStatus) { Text("知道了") } }
                )
            }
            Text(if (includeImages) "将包含应用私有目录中的图片。恢复时只恢复备份容器内明确携带的图片，不会自动恢复外部 content/file URI。" else "不包含图片文件，仅保留图片 URI 元数据；外部图片不会自动恢复。")
            Text("导出备份")
            ExportModeOption(
                selected = exportMode == BackupExportMode.ENCRYPTED,
                title = "加密备份（推荐）",
                description = "使用密码加密并保存为 .anyrec 文件。",
                onClick = { exportMode = BackupExportMode.ENCRYPTED }
            )
            ExportModeOption(
                selected = exportMode == BackupExportMode.PLAIN_JSON,
                title = "明文 JSON 备份",
                description = "保存为 .json 文件，任何能读取该文件的人都可查看内容。",
                onClick = { exportMode = BackupExportMode.PLAIN_JSON }
            )
            androidx.compose.material3.Switch(checked = includeImages, onCheckedChange = { includeImages = it })
            Text("包含图片文件（备份体积会增大）")
            if (exportMode == BackupExportMode.ENCRYPTED) {
                PasswordField("设置备份密码（至少 8 位）", exportPassword) { exportPassword = it }
                PasswordField("确认备份密码", exportConfirm) { exportConfirm = it }
                Button(
                    enabled = exportPassword.length >= 8 && exportPassword == exportConfirm,
                    onClick = { onCreateEncryptedBackup(exportPassword, includeImages) }
                ) { Text("加密备份并保存") }
            } else {
                Button(onClick = onCreatePlainBackup) { Text("明文备份并保存") }
            }
            Text("恢复备份")
            PasswordField("加密备份密码（JSON 备份无需填写）", importPassword) { importPassword = it }
            OutlinedButton(onClick = { onOpenBackup(importPassword.takeIf { it.isNotEmpty() }) }, modifier = Modifier.fillMaxWidth()) {
                Text("选择备份文件")
            }
            preview?.let { snapshot ->
                val summary = snapshot.summary
                Text("已读取：${summary.recordCount} 条记录、${summary.folderCount} 个文件夹、${summary.fieldCount} 个自定义字段、${summary.billCount} 条账单、${summary.categoryCount} 个账单分类。")
                if (summary.imageUriCount > 0) Text("共包含 ${summary.imageUriCount} 个图片引用；图片备份仅恢复容器内图片。")
                Button(onClick = { importMode = BackupImportMode.MERGE }) { Text("合并恢复") }
                Button(onClick = { importMode = BackupImportMode.REPLACE }) { Text("替换本地数据") }
            }
        }
    }
    importMode?.let { mode ->
        val replace = mode == BackupImportMode.REPLACE
        AlertDialog(
            onDismissRequest = { importMode = null },
            title = { Text(if (replace) "替换本地数据？" else "合并恢复？") },
            text = { Text(if (replace) "本机现有记录、文件夹和自定义字段将被删除，且无法撤销。" else "会根据稳定标识合并；本地更新时间较新的同一记录将保留。") },
            confirmButton = { TextButton(onClick = { onImport(mode); importMode = null }) { Text(if (replace) "确认替换" else "确认合并") } },
            dismissButton = { TextButton(onClick = { importMode = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun ExportModeOption(selected: Boolean, title: String, description: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.padding(start = 8.dp)) {
            Text(title)
            Text(description)
        }
    }
}

@Composable
private fun PasswordField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
}
