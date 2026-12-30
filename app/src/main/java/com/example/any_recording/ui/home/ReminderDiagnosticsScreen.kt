package com.example.any_recording.ui.home

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.example.any_recording.ui.common.AppIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.any_recording.ReminderDiagnostic
import com.example.any_recording.ReminderDiagnosticLevel
import com.example.any_recording.ReminderDiagnosticStatus
import com.example.any_recording.ReminderDiagnostics
import com.example.any_recording.data.ReminderAlertMode
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDiagnosticsScreen(
    mode: ReminderAlertMode,
    diagnostic: ReminderDiagnostic,
    onModeChange: (ReminderAlertMode) -> Unit,
    onRefresh: () -> Unit,
    onRescheduleAll: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val notificationStatus = ReminderDiagnostics.notificationPermissionStatus(diagnostic)
    val channelStatus = ReminderDiagnostics.channelStatus(diagnostic, mode)
    val alarmStatus = ReminderDiagnostics.alarmStatus(diagnostic)
    Scaffold(topBar = {
        TopAppBar(title = { Text("提醒与通知") }, navigationIcon = {
            AppIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
        })
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("当前机制", style = MaterialTheme.typography.titleMedium)
                    Text("每条便签保存时，都会按到期日减提前天数设置一次 AlarmManager 闹钟；不是轮询，也不是实时计时器。")
                    Text("列表或网格每分钟刷新仅更新界面状态，不决定系统通知。")
                    Text("从最近任务列表划掉应用不会等同于系统设置中的“强行停止”：本页提醒使用系统 AlarmManager 显式广播，应用进程不存在时系统仍可启动 Receiver。强行停止、关闭通知权限或厂商电池策略可能阻止/延后提醒，应用无法绕过这些系统限制。", style = MaterialTheme.typography.bodySmall)

                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("通知方式", style = MaterialTheme.typography.titleMedium)
                    ReminderAlertMode.entries.forEach { option ->
                        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            RadioButton(selected = mode == option, onClick = { onModeChange(option) })
                            Text(modeLabel(option), Modifier.padding(start = 8.dp))
                        }
                    }
                    Text("当前渠道：${mode.channelName}", style = MaterialTheme.typography.bodySmall)
                    Text("Android 8.0 及以上，通知渠道创建后由系统管理；切换方式会改用独立渠道。声音、震动被系统关闭后，请到渠道设置重新开启。", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            putExtra(Settings.EXTRA_CHANNEL_ID, mode.channelId)
                        })
                    }) { Text("打开当前提醒通知渠道设置") }
                }
            }
            StatusCard("通知权限", notificationStatus)
            StatusCard("当前通知渠道", channelStatus)
            StatusCard("精确闹钟状态", alarmStatus)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("已安排的本地有效提醒：${diagnostic.activeReminderCount} 条")
                    Text("最近触发：${diagnostic.nextTriggerAtMillis?.let(::formatTime) ?: "暂无未来有效提醒"}")
                }
            }
            if (!diagnostic.notificationPermissionGranted || !diagnostic.notificationsEnabled) {
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        data = Uri.parse("package:${context.packageName}")
                    })
                }, modifier = Modifier.fillMaxWidth()) { Text("打开系统通知设置") }
            }
            OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("检查/刷新") }
            Button(onClick = onRescheduleAll, modifier = Modifier.fillMaxWidth()) { Text("重新安排所有有效提醒") }
        }
    }
}

@Composable
private fun StatusCard(title: String, status: ReminderDiagnosticStatus) {
    val color = when (status.level) {
        ReminderDiagnosticLevel.GOOD -> Color(0xFF2E7D32)
        ReminderDiagnosticLevel.WARNING -> Color(0xFFF57C00)
        ReminderDiagnosticLevel.ERROR -> MaterialTheme.colorScheme.error
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(status.text, color = color)
        }
    }
}

private fun modeLabel(mode: ReminderAlertMode): String = when (mode) {
    ReminderAlertMode.DEFAULT -> "默认通知栏"
    ReminderAlertMode.VIBRATE -> "震动提醒"
    ReminderAlertMode.RING -> "响铃提醒"
}

private fun formatTime(millis: Long): String = DateFormat.getDateTimeInstance().format(Date(millis))
