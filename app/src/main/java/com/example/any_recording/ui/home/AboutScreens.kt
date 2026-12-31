package com.example.any_recording.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.any_recording.BuildConfig

private const val ProjectGitHubUrl = "https://github.com/huizhang557/any-recording"

@Composable
fun AboutScreen(onBack: () -> Unit, onLicenses: () -> Unit, onPrivacy: () -> Unit, onChangelog: () -> Unit, updateRelease: com.example.any_recording.data.VersionRelease? = null) {
    val context = LocalContext.current
    InformationScreenScaffold(title = "关于", onBack = onBack) { modifier ->
        Column(modifier = modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Info, "随手记应用图标")
            Text("随手记", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val buildType = if (BuildConfig.DEBUG) "Debug" else "Release"
            Text("版本 ${BuildConfig.VERSION_NAME} ($buildType)", style = MaterialTheme.typography.bodyMedium)
            InformationCard {
                InformationRow("GitHub 项目", ProjectGitHubUrl, { Icon(Icons.AutoMirrored.Filled.OpenInNew, "在浏览器打开 GitHub 项目") }, { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) }) {
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ProjectGitHubUrl))) } catch (_: ActivityNotFoundException) { }
                }
                HorizontalDivider()
                InformationRow("开源许可与声明", "查看本应用使用的主要开源组件许可信息", { Icon(Icons.Default.Description, "开源许可与声明") }, { Icon(Icons.Default.ChevronRight, null) }, onLicenses)
                HorizontalDivider()
                InformationRow("隐私说明", "了解本机存储、提醒和备份处理方式", { Icon(Icons.Default.PrivacyTip, "隐私说明") }, { Icon(Icons.Default.ChevronRight, null) }, onPrivacy)
                HorizontalDivider()
                InformationRow("更新日志", "查看已发布版本与当前开发说明", { Icon(Icons.Default.Info, "更新日志") }, { Icon(Icons.Default.ChevronRight, null) }, onChangelog)
            }
        }
    }
}

@Composable
fun UpdateDetailsScreen(release: com.example.any_recording.data.VersionRelease, currentVersion: String, onBack: () -> Unit) {
    val context = LocalContext.current
    InformationScreenScaffold(title = "更新详情", onBack = onBack) { modifier ->
        Column(modifier = modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InformationText("最新版本：${release.latestVersion}")
            InformationText("当前版本：$currentVersion")
            release.publishedAt?.let { InformationText("发布时间：${it.take(10)}") }
            InformationText(release.title.ifBlank { "版本更新" })
            InformationText(release.body.ifBlank { "此 Release 未填写更新内容。" })
            if (com.example.any_recording.data.isSafeGitHubReleaseUrl(release.htmlUrl)) {
                androidx.compose.material3.Button(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))) }
                        .onFailure { Toast.makeText(context, "无法打开发布页面", Toast.LENGTH_SHORT).show() }
                }) { Text("打开发布页面") }
            }
        }
    }
}

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    InformationScreenScaffold(title = "开源许可与声明", onBack = onBack) { modifier ->
        Column(modifier = modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            InformationText("本应用使用 Kotlin、Jetpack Compose、AndroidX（包括 Activity、Core、Lifecycle、Navigation 与 Room）等开源组件。")
            InformationText("上述主要组件采用 Apache License, Version 2.0 授权。许可文本可在 https://www.apache.org/licenses/LICENSE-2.0 查看；组件的源码仓库和随附声明是其完整版权与许可信息的权威来源。")
            InformationText("此页面列出应用直接使用的主要开源技术，不替代各组件发布包中随附的完整 NOTICE、版权声明或传递依赖声明。")
        }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    InformationScreenScaffold(title = "隐私说明", onBack = onBack) { modifier ->
        Column(modifier = modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            InformationText("随手记在本机处理和存储便签、文件夹、提醒和相关设置。应用不提供云同步、广告、统计或第三方数据上传；可选应用内浏览器仅加载你确认的 HTTP/HTTPS 地址。")
            InformationText("访问锁仅用于限制应用界面中的访问；数据库中的便签内容仍以明文保存在本机，并未加密。请勿将访问锁视为数据加密或安全备份。")
            InformationText("到期提醒是可选功能。只有在你启用提醒并授予通知权限后，应用才会在本机显示提醒通知；你可以随时在系统设置中关闭通知权限。")
            InformationText("备份由你主动创建和选择保存位置。你可选择密码加密备份，也可选择明文 JSON 备份；明文文件可被任何能够读取该文件的人查看。请妥善保管加密备份密码，遗失后应用无法恢复该备份内容。")
            InformationText("备份默认仅保存图片 URI 元数据；导出时可选包含图片文件。带图片备份会加密保存到你选择的位置，图片仍只来自应用私有目录；当前版本带图片备份仅支持导出，暂不支持恢复。")
            InformationText("应用当前不使用相机权限；关闭可选应用内浏览器后，不会提供网页访问入口。")
        }
    }
}

@Composable
fun ChangelogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var feed by remember { mutableStateOf<ReleaseFeed?>(null) }
    var loading by remember { mutableStateOf(true) }
    var selectedRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    LaunchedEffect(Unit) {
        feed = GitHubReleases.load(context)
        loading = false
    }
    selectedRelease?.let { release ->
        ReleaseDetailScreen(release = release, onBack = { selectedRelease = null }, context = context)
        return
    }
    InformationScreenScaffold(title = "更新日志", onBack = onBack) { modifier ->
        Column(modifier = modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) Text("正在从 GitHub 获取更新日志…", style = MaterialTheme.typography.bodyMedium)
            feed?.error?.let { error ->
                Text(if (feed?.fromCache == true) "网络获取失败，当前显示缓存内容：$error" else "无法获取 GitHub 更新日志：$error", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            val releases = feed?.releases.orEmpty()
            if (!loading && releases.isEmpty()) Text("GitHub 暂无已发布的 Release。", style = MaterialTheme.typography.bodyMedium)
            releases.forEach { release ->
                InformationCard {
                    InformationRow(
                        title = release.name,
                        subtitle = release.publishedAt.take(10).ifBlank { "查看此版本更新详情" },
                        leadingIcon = { Icon(Icons.Default.Description, "版本 ${release.name}") },
                        trailingIcon = { Icon(Icons.Default.ChevronRight, "查看更新详情") },
                        onClick = { selectedRelease = release }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReleaseDetailScreen(release: GitHubRelease, onBack: () -> Unit, context: android.content.Context) {
    InformationScreenScaffold(title = release.name, onBack = onBack) { modifier ->
        Column(modifier = modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            InformationText(release.body.ifBlank { "此 Release 未填写说明。" })
            Text(
                "在 GitHub 查看此版本",
                modifier = Modifier.clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))) } },
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InformationScreenScaffold(title: String, onBack: () -> Unit, content: @Composable (Modifier) -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(title) }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
        })
    }) { paddingValues -> content(Modifier.fillMaxSize().padding(paddingValues).padding(16.dp)) }
}

@Composable
private fun InformationCard(content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) { content() }
}

@Composable
private fun InformationRow(title: String, subtitle: String, leadingIcon: @Composable () -> Unit, trailingIcon: @Composable () -> Unit, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(title) }, supportingContent = { Text(subtitle) }, leadingContent = leadingIcon, trailingContent = trailingIcon, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick))
}

@Composable
private fun InformationText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge)
}
