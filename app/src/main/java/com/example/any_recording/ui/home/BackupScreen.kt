package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.BackupImportMode
import com.example.any_recording.data.BackupSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    preview: BackupSnapshot?,
    onCreateBackup: (String) -> Unit,
    onOpenBackup: (String) -> Unit,
    onImport: (BackupImportMode) -> Unit,
    onBack: () -> Unit
) {
    var exportPassword by rememberSaveable { mutableStateOf("") }
    var exportConfirm by rememberSaveable { mutableStateOf("") }
    var importPassword by rememberSaveable { mutableStateOf("") }
    var importMode by rememberSaveable { mutableStateOf<BackupImportMode?>(null) }
    Scaffold(topBar = { TopAppBar(title = { Text("备份与恢复") }, navigationIcon = { TextButton(onClick = onBack) { Text("返回") } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("备份会使用密码加密后保存为 .anyrecording 文件。不会生成明文临时文件。", modifier = Modifier.fillMaxWidth())
            Text("导出的图片仅包含 URI 元数据，不会打包图片文件；导入到其他设备后图片可能不可用。")
            Text("导出备份")
            PasswordField("设置备份密码（至少 8 位）", exportPassword) { exportPassword = it }
            PasswordField("确认备份密码", exportConfirm) { exportConfirm = it }
            Button(enabled = exportPassword.length >= 8 && exportPassword == exportConfirm, onClick = { onCreateBackup(exportPassword) }) { Text("选择位置并导出") }
            Text("恢复备份")
            PasswordField("输入备份密码", importPassword) { importPassword = it }
            Button(enabled = importPassword.length >= 8, onClick = { onOpenBackup(importPassword) }) { Text("选择备份文件") }
            preview?.let { snapshot ->
                val summary = snapshot.summary
                Text("已解密：${summary.recordCount} 条记录、${summary.folderCount} 个文件夹、${summary.fieldCount} 个自定义字段。")
                if (summary.imageUriCount > 0) Text("其中 ${summary.imageUriCount} 条记录含图片 URI 元数据。")
                Button(onClick = { importMode = BackupImportMode.MERGE }) { Text("合并恢复") }
                Button(onClick = { importMode = BackupImportMode.REPLACE }) { Text("替换本地数据") }
            }
        }
    }
    importMode?.let { mode ->
        val replace = mode == BackupImportMode.REPLACE
        AlertDialog(onDismissRequest = { importMode = null }, title = { Text(if (replace) "替换本地数据？" else "合并恢复？") }, text = { Text(if (replace) "本机现有记录、文件夹和自定义字段将被删除，且无法撤销。" else "会根据稳定标识合并；本地更新时间较新的同一记录将保留。") }, confirmButton = { TextButton(onClick = { onImport(mode); importMode = null }) { Text(if (replace) "确认替换" else "确认合并") } }, dismissButton = { TextButton(onClick = { importMode = null }) { Text("取消") } })
    }
}

@Composable
private fun PasswordField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
}
