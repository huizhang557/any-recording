package com.example.any_recording

import android.content.Intent
import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.any_recording.data.BackupImageContainerCodec
import com.example.any_recording.data.BackupJsonCodec
import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.data.BrowserPreferences
import com.example.any_recording.data.EncryptedBackupCodec
import com.example.any_recording.data.Folder
import com.example.any_recording.data.FolderSwipeDirection
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordAppearancePreferences
import com.example.any_recording.data.QrImportLimitPreferences
import com.example.any_recording.data.QrImportUsageRepository

import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordSort
import com.example.any_recording.ui.home.AboutScreen
import com.example.any_recording.ui.home.AccessLockDialog
import com.example.any_recording.ui.home.BackupScreen
import com.example.any_recording.ui.home.BrowserScreen
import com.example.any_recording.ui.home.ChangelogScreen
import com.example.any_recording.ui.home.FolderScreen
import com.example.any_recording.ui.home.HomeScreen
import com.example.any_recording.ui.home.LicensesScreen
import com.example.any_recording.ui.home.NoteDetailScreen
import com.example.any_recording.ui.home.PrivacyScreen
import com.example.any_recording.ui.home.QrImportPreviewScreen
import com.example.any_recording.ui.home.QrScannerScreen
import com.example.any_recording.data.ReminderAlertMode
import com.example.any_recording.data.ReminderPreferences
import com.example.any_recording.ui.home.ReminderDiagnosticsScreen
import com.example.any_recording.ui.home.SettingsScreen
import com.example.any_recording.ui.home.TodoScreen
import com.example.any_recording.ui.home.UpdateDetailsScreen
import com.example.any_recording.ui.home.VersionUpdateHistoryScreen
import com.example.any_recording.data.StoragePreferences
import com.example.any_recording.data.documentDisplayName
import com.example.any_recording.data.createTreeDocumentUri
import com.example.any_recording.data.ensureDefaultApkDirectory
import com.example.any_recording.data.ensureDefaultPublicDirectories
import com.example.any_recording.data.PUBLIC_APK_DISPLAY_PATH
import com.example.any_recording.data.PUBLIC_BACKUP_DISPLAY_PATH
import com.example.any_recording.ui.home.BillingScreen
import com.example.any_recording.ui.record.EditScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.any_recording.data.AppNoteQrCodec
import com.example.any_recording.data.AppNoteQrPayload
import com.example.any_recording.data.VersionCheckState
import com.example.any_recording.data.VersionCheckViewModel
import com.example.any_recording.ui.theme.AnyrecordingTheme

private fun openPublicDirectory(context: android.content.Context, treeUri: Uri?) {
    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    treeUri?.let { intent.putExtra("android.provider.extra.INITIAL_URI", it) }
    context.startActivity(intent)
}

private const val IMAGE_URIS_KEY = "imageUris"

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_OPEN_RECORD = "com.example.any_recording.action.OPEN_RECORD"
        const val EXTRA_RECORD_ID = "record_id"
        fun openRecordIntent(context: android.content.Context, recordId: Long): Intent =
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_RECORD
                putExtra(EXTRA_RECORD_ID, recordId)
            }

        fun openRecordId(intent: Intent?): Long? = parseOpenRecordId(
            action = intent?.action,
            recordId = intent?.getLongExtra(EXTRA_RECORD_ID, 0L) ?: 0L
        )

        fun installUpdateIntent(context: android.content.Context, file: java.io.File, version: String): Intent =
            installUpdateIntent(context, Uri.fromFile(file).toString(), version, true)

        fun installUpdateIntent(context: android.content.Context, uri: Uri, version: String): Intent =
            installUpdateIntent(context, uri.toString(), version, false)

        private fun installUpdateIntent(context: android.content.Context, value: String, version: String, isFile: Boolean): Intent =
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_INSTALL_UPDATE
                if (isFile) putExtra(EXTRA_UPDATE_FILE, value) else putExtra(EXTRA_UPDATE_URI, value)
                putExtra(EXTRA_UPDATE_VERSION, version)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

        const val ACTION_INSTALL_UPDATE = "com.example.any_recording.action.INSTALL_UPDATE"
        const val EXTRA_UPDATE_FILE = "update_file"
        const val EXTRA_UPDATE_URI = "update_uri"
        const val EXTRA_UPDATE_VERSION = "update_version"
    }

    private var openRecordId by mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openRecordId = openRecordId(intent) ?: 0L
        enableEdgeToEdge()
        setContent { ThemedRecordApp(notificationRecordId = openRecordId.takeIf { it != 0L }) }
        if (intent.action == ACTION_INSTALL_UPDATE) {
            intent.getStringExtra(EXTRA_UPDATE_URI)?.let { uri -> runCatching { (application as AnyRecordingApplication).versionDownloadManager.install(Uri.parse(uri)) } }
                ?: intent.getStringExtra(EXTRA_UPDATE_FILE)?.let { path -> runCatching { (application as AnyRecordingApplication).versionDownloadManager.install(java.io.File(path)) } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRecordId = openRecordId(intent) ?: 0L
        if (intent.action == ACTION_INSTALL_UPDATE) {
            intent.getStringExtra(EXTRA_UPDATE_URI)?.let { uri -> runCatching { (application as AnyRecordingApplication).versionDownloadManager.install(Uri.parse(uri)) } }
                ?: intent.getStringExtra(EXTRA_UPDATE_FILE)?.let { path -> runCatching { (application as AnyRecordingApplication).versionDownloadManager.install(java.io.File(path)) } }
        }
    }
}

@Composable
private fun ThemedRecordApp(viewModel: RecordViewModel = viewModel(), notificationRecordId: Long? = null) {
    val context = LocalContext.current
    val appearancePreferences = remember(context) { RecordAppearancePreferences(context) }
    val appearanceSettings by appearancePreferences.changes().collectAsStateWithLifecycle(appearancePreferences.current())
    AnyrecordingTheme(
        appBackgroundColor = appearanceSettings.appBackgroundColor,
        eyeComfortEnabled = appearanceSettings.eyeComfortEnabled,
        eyeComfortStrength = appearanceSettings.eyeComfortStrength
    ) {
        RecordApp(viewModel = viewModel, notificationRecordId = notificationRecordId)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun RecordApp(viewModel: RecordViewModel = viewModel(), notificationRecordId: Long? = null) {
    val versionCheckViewModel: VersionCheckViewModel = viewModel()
    val versionCheckState by versionCheckViewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val todos by viewModel.todos.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val billCategories by viewModel.billCategories.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val operationState by viewModel.operationState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Record?>(null) }
    var batchDelete by remember { mutableStateOf<List<Record>?>(null) }
    var pendingRecordUnlock by remember { mutableStateOf<Record?>(null) }
    var pendingFolderUnlock by remember { mutableStateOf<Folder?>(null) }
    var afterRecordUnlock by remember { mutableStateOf<(() -> Unit)?>(null) }
    var afterFolderUnlock by remember { mutableStateOf<(() -> Unit)?>(null) }
    val requestRecordAccess: (Record, () -> Unit) -> Unit = { record, onUnlocked ->
        val lockedFolder = record.folderId
            ?.let { folderId -> folders.firstOrNull { it.id == folderId } }
            ?.takeIf { !viewModel.isFolderUnlocked(it) }
        if (!viewModel.isRecordUnlocked(record)) {
            pendingRecordUnlock = record
            afterRecordUnlock = onUnlocked
        } else if (lockedFolder != null) {
            pendingFolderUnlock = lockedFolder
            afterFolderUnlock = onUnlocked
        }
    }
    val context = LocalContext.current
    val reminderPreferences = remember(context) { ReminderPreferences(context) }
    val reminderMode by reminderPreferences.changes().collectAsStateWithLifecycle(reminderPreferences.currentMode())
    var reminderDiagnosticRefresh by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val reminderDiagnostic = remember(records, reminderMode, reminderDiagnosticRefresh) {
        createReminderDiagnostic(context, records, reminderMode, System.currentTimeMillis())
    }
    val browserPreferences = remember(context) { BrowserPreferences(context) }
    val browserSettings by browserPreferences.changes().collectAsStateWithLifecycle(browserPreferences.current())
    val appearancePreferences = remember(context) { RecordAppearancePreferences(context) }
    val appearanceSettings by appearancePreferences.changes().collectAsStateWithLifecycle(appearancePreferences.current())
    val qrImportLimitPreferences = remember(context) { QrImportLimitPreferences(context) }
    val qrDefaultMaxImports by qrImportLimitPreferences.changes().collectAsStateWithLifecycle(qrImportLimitPreferences.currentMaxImports())
    val qrImportUsageRepository = remember(context) { QrImportUsageRepository(context) }
    var pendingEncryptedImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var encryptedImportPassword by remember { mutableStateOf("") }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var pendingBackupIncludesImages by remember { mutableStateOf(false) }
    val storagePreferences = remember(context) { StoragePreferences(context) }
    val versionDownloadManager = remember(context) {
        (context.applicationContext as AnyRecordingApplication).versionDownloadManager
    }
    val downloadState by versionDownloadManager.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var backupTreeUri by remember { mutableStateOf(storagePreferences.backupTreeUri()) }
    var apkTreeUri by remember { mutableStateOf(storagePreferences.apkTreeUri()) }
    LaunchedEffect(Unit) {
        val root = storagePreferences.rootTreeUri()
        if (root != null) runCatching { withContext(Dispatchers.IO) { ensureDefaultPublicDirectories(context, root) } }
            .onSuccess { directories -> storagePreferences.setRootTreeUri(directories.rootTreeUri); storagePreferences.setBackupTreeUri(directories.backupTreeUri); storagePreferences.setApkTreeUri(directories.apkTreeUri); backupTreeUri = directories.backupTreeUri; apkTreeUri = directories.apkTreeUri; versionDownloadManager.setApkTreeUri(directories.apkTreeUri) }
            .onFailure { viewModel.reportError("无法访问 Download，请重新授权 Download") }
    }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                .onSuccess {
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { ensureDefaultPublicDirectories(context, uri) } }
                            .onSuccess { directories ->
                                storagePreferences.setRootTreeUri(directories.rootTreeUri)
                                storagePreferences.setBackupTreeUri(directories.backupTreeUri)
                                storagePreferences.setApkTreeUri(directories.apkTreeUri)
                                backupTreeUri = directories.backupTreeUri
                                apkTreeUri = directories.apkTreeUri
                                versionDownloadManager.setApkTreeUri(directories.apkTreeUri)
                            }
                            .onFailure { viewModel.reportError("无法创建 Download/anyrecording/backup，请重新选择保存位置") }
                    }
                }
                .onFailure { viewModel.reportError("无法授权备份保存目录，请重新选择") }
        }
    }
    val apkTreePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                .onSuccess {
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { ensureDefaultPublicDirectories(context, uri) } }
                            .onSuccess { directories ->
                                storagePreferences.setRootTreeUri(directories.rootTreeUri)
                                storagePreferences.setBackupTreeUri(directories.backupTreeUri)
                                storagePreferences.setApkTreeUri(directories.apkTreeUri)
                                backupTreeUri = directories.backupTreeUri
                                apkTreeUri = directories.apkTreeUri
                                versionDownloadManager.setApkTreeUri(directories.apkTreeUri)
                            }
                            .onFailure { viewModel.reportError("无法创建 Download/anyrecording/apk，请重新选择保存位置") }
                    }
                }
                .onFailure { viewModel.reportError("无法授权 APK 保存目录，请重新选择") }
        }
    }
    LaunchedEffect(storagePreferences.rootTreeUri()) {
        if (storagePreferences.rootTreeUri() == null) {
            treePicker.launch(null)
        }
    }
    var backupPreview by remember { mutableStateOf<BackupSnapshot?>(null) }
    var backupRestorePlan by remember { mutableStateOf<BackupImageContainerCodec.RestorePlan?>(null) }
    var pendingMarkdownZipPreview by remember { mutableStateOf<com.example.any_recording.data.MarkdownZipImportPreview?>(null) }
    val markdownZipImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.contentResolver.openInputStream(uri)?.let { input -> viewModel.parseMarkdownZip(input) { pendingMarkdownZipPreview = it } }
            ?: viewModel.reportError("无法读取 Markdown ZIP")
    }
    var qrImportPayload by remember { mutableStateOf<AppNoteQrPayload?>(null) }
    var billQrImportPayload by remember { mutableStateOf<com.example.any_recording.data.AppBillQrPayload?>(null) }
    var billBundleQrImportPayload by remember { mutableStateOf<com.example.any_recording.data.BillBundleQrPayload?>(null) }
    var billQrContent by remember { mutableStateOf<String?>(null) }
    var billBundleQrContent by remember { mutableStateOf<Pair<String, com.example.any_recording.data.BillBundleQrPayload>?>(null) }
    val encryptedBackupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = pendingBackupPassword
        if (uri != null && password != null) context.contentResolver.openOutputStream(uri)?.let { viewModel.exportBackup(it, password.toCharArray(), pendingBackupIncludesImages) }
        pendingBackupPassword = null; pendingBackupIncludesImages = false
    }
    val plainBackupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { selectedUri -> context.contentResolver.openOutputStream(selectedUri)?.let(viewModel::exportPlainBackup) }
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取备份文件") }
            .onSuccess { bytes ->
                if (EncryptedBackupCodec.hasMagic(bytes)) {
                    if (pendingBackupPassword.isNullOrEmpty()) {
                        pendingEncryptedImportBytes = bytes
                        encryptedImportPassword = ""
                    } else {
                        runCatching {
                            val decrypted = EncryptedBackupCodec.read(bytes.inputStream(), pendingBackupPassword!!.toCharArray())
                            if (BackupImageContainerCodec.hasImageContainer(decrypted)) {
                                BackupImageContainerCodec.read(decrypted).also { backupRestorePlan = it }.snapshot
                            } else {
                                backupRestorePlan = null
                                BackupJsonCodec.decode(decrypted)
                            }
                        }
                            .onSuccess { backupPreview = it }
                            .onFailure { viewModel.reportError(it.message ?: "无法读取备份") }
                    }
                } else {
                    runCatching { BackupJsonCodec.decode(bytes) }
                        .onSuccess { backupPreview = it }
                        .onFailure { viewModel.reportError(it.message ?: "无法读取备份") }
                }
            }
            .onFailure { viewModel.reportError(it.message ?: "无法读取备份") }
        pendingBackupPassword = null
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        viewModel.persistPickedImages(uris) { storedUris ->
            if (storedUris.isNotEmpty()) {
                navController.currentBackStackEntry?.savedStateHandle?.set<ArrayList<String>>(IMAGE_URIS_KEY, ArrayList(storedUris))
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) viewModel.reportError("未获得通知权限。请在系统应用设置中允许通知，否则到期提醒不会显示。")
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) navController.navigate("scanner") else viewModel.reportError("未获得相机权限，无法扫一扫。请在系统应用设置中允许相机权限。")
    }
    androidx.compose.runtime.LaunchedEffect(notificationRecordId) {
        notificationRecordId?.let { recordId ->
            navController.navigate("detail/$recordId") { launchSingleTop = true }
        }
    }

    pendingRecordUnlock?.let { record ->
        AccessLockDialog(
            title = "解锁便签",
            onDismiss = { pendingRecordUnlock = null; afterRecordUnlock = null },
            onUnlock = { password ->
                viewModel.unlockRecord(record, password).also { unlocked ->
                    if (unlocked) {
                        pendingRecordUnlock = null
                        afterRecordUnlock?.invoke()
                        afterRecordUnlock = null
                    }
                }
            }
        )
    }
    pendingFolderUnlock?.let { folder ->
        AccessLockDialog(
            title = "解锁文件夹",
            onDismiss = { pendingFolderUnlock = null; afterFolderUnlock = null },
            onUnlock = { password ->
                viewModel.unlockFolder(folder, password).also { unlocked ->
                    if (unlocked) {
                        pendingFolderUnlock = null
                        afterFolderUnlock?.invoke()
                        afterFolderUnlock = null
                    }
                }
            }
        )
    }

    batchDelete?.let { selected ->
        AlertDialog(
            onDismissRequest = { batchDelete = null },
            title = { Text("批量删除 ${selected.size} 条便签？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    selected.forEach(viewModel::delete)
                    batchDelete = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { batchDelete = null }) { Text("取消") } }
        )
    }
    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null }, title = { Text("删除便签？") }, text = { Text("删除后无法恢复。") },
            confirmButton = { TextButton(onClick = { viewModel.delete(record); pendingDelete = null; navController.popBackStack() }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }
    pendingMarkdownZipPreview?.let { preview ->
        com.example.any_recording.ui.home.MarkdownZipImportPreviewScreen(preview, onBack = { pendingMarkdownZipPreview = null }) {
            viewModel.importMarkdownZip(preview) { pendingMarkdownZipPreview = null; navController.navigateToTopLevel("home") }
        }
    }


    pendingEncryptedImportBytes?.let { encryptedBytes ->
        val passwordFocusRequester = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            passwordFocusRequester.requestFocus()
            keyboardController?.show()
        }
        AlertDialog(
            onDismissRequest = { pendingEncryptedImportBytes = null },
            title = { Text("输入备份密码") },
            text = { androidx.compose.material3.OutlinedTextField(value = TextFieldValue(encryptedImportPassword, TextRange(encryptedImportPassword.length)), onValueChange = { encryptedImportPassword = it.text }, modifier = androidx.compose.ui.Modifier.focusRequester(passwordFocusRequester), label = { Text("备份密码") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true) },
            confirmButton = {
                TextButton(
                    enabled = encryptedImportPassword.length >= 8,
                    onClick = {
                        runCatching {
                        val decrypted = EncryptedBackupCodec.read(encryptedBytes.inputStream(), encryptedImportPassword.toCharArray())
                        if (BackupImageContainerCodec.hasImageContainer(decrypted)) {
                            BackupImageContainerCodec.read(decrypted).also { backupRestorePlan = it; backupPreview = it.snapshot }.snapshot
                        } else {
                            backupRestorePlan = null
                            BackupJsonCodec.decode(decrypted)
                        }
                    }
                            .onSuccess { backupPreview = it; pendingEncryptedImportBytes = null }
                            .onFailure { viewModel.reportError(it.message ?: "无法读取备份") }
                    }
                ) { Text("读取") }
            },
            dismissButton = { TextButton(onClick = { pendingEncryptedImportBytes = null }) { Text("取消") } }
        )
    }

    billQrContent?.let { encoded -> com.example.any_recording.ui.home.BillQrShareDialog(encoded, qrDefaultMaxImports) { billQrContent = null } }
    billBundleQrContent?.let { (encoded, payload) -> com.example.any_recording.ui.home.BillBundleQrShareDialog(encoded, payload) { billBundleQrContent = null } }

    NavHost(navController, startDestination = "home") {
        composable("home") {
            val filter by viewModel.currentFilter.collectAsStateWithLifecycle()
            HomeRoute(
                records, folders, filter.copy(favoritesOnly = false), false, browserSettings.enabled, navController, viewModel,
                onRecordUnlockRequest = { record -> requestRecordAccess(record) { navController.navigate("detail/${record.id}") } },
                onFolderUnlockRequest = { folder ->
                    if (viewModel.isFolderUnlocked(folder)) {
                        viewModel.updateFilter { current -> current.copy(folderId = folder.id, uncategorizedOnly = false) }
                    } else {
                        pendingFolderUnlock = folder
                        afterFolderUnlock = { viewModel.updateFilter { current -> current.copy(folderId = folder.id, uncategorizedOnly = false) } }
                    }
                },
                appearanceSettings = appearanceSettings,
                onImport = { markdownZipImport.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                onScan = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) navController.navigate("scanner")
                    else cameraPermission.launch(Manifest.permission.CAMERA)
                }
            )
        }
        composable("favorites") {
            val filter by viewModel.currentFilter.collectAsStateWithLifecycle()
            HomeRoute(
                records, folders, filter.copy(favoritesOnly = true), true, browserSettings.enabled, navController, viewModel,
                onRecordUnlockRequest = { record -> requestRecordAccess(record) { navController.navigate("detail/${record.id}") } },
                onFolderUnlockRequest = { folder ->
                    if (viewModel.isFolderUnlocked(folder)) {
                        viewModel.updateFilter { current -> current.copy(folderId = folder.id, uncategorizedOnly = false) }
                    } else {
                        pendingFolderUnlock = folder
                        afterFolderUnlock = { viewModel.updateFilter { current -> current.copy(folderId = folder.id, uncategorizedOnly = false) } }
                    }
                },
                appearanceSettings = appearanceSettings,
                onImport = { markdownZipImport.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                onScan = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) navController.navigate("scanner")
                    else cameraPermission.launch(Manifest.permission.CAMERA)
                }
            )
        }
        composable("todo") {
            TodoScreen(
                todos,
                viewModel::toggleTodo,
                { navController.navigate("detail/${it.id}") },
                viewModel::isRecordAccessible,
                { record -> requestRecordAccess(record) { navController.navigate("detail/${record.id}") } },
                { navController.navigateToTopLevel("home") },
                { navController.navigateToTopLevel("favorites") },
                { navController.navigateToTopLevel("billing") },
                browserSettings.enabled,
                { navController.navigateToTopLevel("browser") }
            )
        }
        composable("billing") {
            BillingScreen(
                bills = bills,
                categories = billCategories,
                browserEnabled = browserSettings.enabled,
                onSave = { bill, onSuccess, onError -> viewModel.saveBill(bill, onSuccess, onError) },
                onDelete = viewModel::deleteBill,
                onAddCategory = viewModel::addBillCategory,
                onRenameCategory = viewModel::renameBillCategory,
                onDeleteCategory = viewModel::deleteBillCategory,
                onReorder = viewModel::reorderBillCategories,
                onNotes = { navController.navigateToTopLevel("home") },
                onFavorites = { navController.navigateToTopLevel("favorites") },
                onTodo = { navController.navigateToTopLevel("todo") },
                onBilling = { navController.navigateToTopLevel("billing") },
                onSettings = { navController.navigateToTopLevel("settings") },
                onBrowser = { navController.navigateToTopLevel("browser") },
                onShareQr = { bill, categoryName -> runCatching { com.example.any_recording.data.AppBillQrCodec.encode(com.example.any_recording.data.AppBillQrCodec.fromBill(bill, categoryName, qrDefaultMaxImports)) }.onSuccess { billQrContent = it }.onFailure { viewModel.reportError(it.message ?: "无法生成账单二维码") } },
                onShareBundleQr = { bundle -> runCatching { val adjusted = bundle.copy(maxImports = qrDefaultMaxImports); com.example.any_recording.data.BillBundleQrCodec.encode(adjusted) to adjusted }.onSuccess { billBundleQrContent = it }.onFailure { viewModel.reportError(it.message ?: "无法生成集合账单二维码") } }
            )
        }
        composable("browser") {
            BrowserScreen(browserSettings.url) { navController.navigateToTopLevel("home") }
        }
        composable("settings") { entry ->
            val enterToken = entry.id.hashCode().toLong()
            androidx.compose.runtime.LaunchedEffect(entry.id) { versionCheckViewModel.checkOnEnter(enterToken) }
            SettingsScreen(
                browserSettings = browserSettings,
                onBrowserSettingsChange = browserPreferences::update,
                onOpenBrowser = { navController.navigateToTopLevel("browser") },
                onFolders = { navController.navigate("folders") },
                onBackup = { navController.navigate("backup") },
                onAbout = { navController.navigate("about") },
                onVersionUpdates = { navController.navigate("version-updates") },
                onOpenReminderDiagnostics = { navController.navigate("reminder-diagnostics") },
                folderSwipeDirection = appearanceSettings.folderSwipeDirection,
                onFolderSwipeDirectionChange = appearancePreferences::updateFolderSwipeDirection,
                onNavigateToNotes = { navController.navigateToTopLevel("home") },
                onNavigateToFavorites = { navController.navigateToTopLevel("favorites") },
                onNavigateToTodo = { navController.navigateToTopLevel("todo") },
                onNavigateToBilling = { navController.navigateToTopLevel("billing") },
                onNavigateToBrowser = { navController.navigateToTopLevel("browser") },
                favoriteColor = appearanceSettings.favoriteColor,
                pinnedColor = appearanceSettings.pinnedColor,
                regularColor = appearanceSettings.regularColor,
                onFavoriteColorChange = appearancePreferences::updateFavoriteColor,
                onPinnedColorChange = appearancePreferences::updatePinnedColor,
                onRegularColorChange = appearancePreferences::updateRegularColor,
                appBackgroundColor = appearanceSettings.appBackgroundColor,
                onAppBackgroundColorChange = appearancePreferences::updateAppBackgroundColor,
                onResetAppBackgroundColor = appearancePreferences::resetAppBackgroundColor,
                onResetNoteBackgroundColors = appearancePreferences::resetNoteBackgroundColors,
                eyeComfortEnabled = appearanceSettings.eyeComfortEnabled,
                eyeComfortStrength = appearanceSettings.eyeComfortStrength,
                onEyeComfortEnabledChange = appearancePreferences::updateEyeComfortEnabled,
                onEyeComfortStrengthChange = appearancePreferences::updateEyeComfortStrength,
                onQrDefaultMaxImportsChange = qrImportLimitPreferences::updateDefaultMaxImports,
                versionCheckState = versionCheckState,
                onRetryVersionCheck = versionCheckViewModel::retry,
                onOpenUpdateDetails = { if (versionCheckState is VersionCheckState.Available) navController.navigate("update-details") }

            )
        }
        composable("reminder-diagnostics") {
            ReminderDiagnosticsScreen(
                mode = reminderMode,
                diagnostic = reminderDiagnostic,
                onModeChange = { mode ->
                    reminderPreferences.updateMode(mode)
                    ReminderScheduler.createNotificationChannel(context, mode)
                    reminderDiagnosticRefresh = System.currentTimeMillis()
                },
                onRefresh = { reminderDiagnosticRefresh = System.currentTimeMillis() },
                onRescheduleAll = {
                    viewModel.rescheduleAllReminders { reminderDiagnosticRefresh = System.currentTimeMillis() }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable("update-details") {
            val release = (versionCheckState as? VersionCheckState.Available)?.release
            if (release != null) UpdateDetailsScreen(release, BuildConfig.VERSION_NAME) { navController.popBackStack() }
        }
        composable("version-updates") {
            VersionUpdateHistoryScreen(
                currentVersion = BuildConfig.VERSION_NAME,
                onBack = { navController.popBackStack() },
                downloadState = downloadState,
                apkLocation = if (apkTreeUri == null) "目录不可用，请授权 Download" else PUBLIC_APK_DISPLAY_PATH,
                onChooseApkLocation = { apkTreePicker.launch(null) },
                onOpenApkDirectory = { openPublicDirectory(context, apkTreeUri) },
                onPause = { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.pause() },
                onResume = { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.resume() },
                onCancel = { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.cancel() },
                onCleanup = { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.cleanupTask() },
                onDismissMessage = { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.dismissMessage() },
                onDelete = { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.deleteCompleted() },
                onDownload = { release, isRollback -> (context.applicationContext as AnyRecordingApplication).versionDownloadManager.start(release, isRollback) },
                onInstall = { completed -> completed.contentUri?.let { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.install(it) } ?: completed.file?.let { (context.applicationContext as AnyRecordingApplication).versionDownloadManager.install(it) } }
            )
        }
        composable("about") {
            AboutScreen(
                onBack = { navController.popBackStack() },
                onLicenses = { navController.navigate("licenses") },
                onPrivacy = { navController.navigate("privacy") },
                onChangelog = { navController.navigate("changelog") }
            )
        }
        composable("licenses") { LicensesScreen { navController.popBackStack() } }
        composable("privacy") { PrivacyScreen { navController.popBackStack() } }
        composable("changelog") { ChangelogScreen { navController.popBackStack() } }
        composable("backup") {
            BackupScreen(
                preview = backupPreview,
                onCreateEncryptedBackup = { password, includeImages ->
                    pendingBackupPassword = password; pendingBackupIncludesImages = includeImages
                    val name = if (includeImages) "any-recording-backup-with-images.anyrec" else "any-recording-backup.anyrec"
                    val tree = backupTreeUri
                    if (tree == null) {
                        viewModel.reportError("目录不可用，请授权 Download")
                    } else runCatching {
                        val uri = createTreeDocumentUri(context, tree, name, "application/octet-stream")
                        context.contentResolver.openOutputStream(uri)?.let { viewModel.exportBackup(it, password.toCharArray(), includeImages) } ?: error("目录不可写")
                    }.onFailure { viewModel.reportError("备份目录不可写，请重新选择保存位置") }
                    pendingBackupPassword = null; pendingBackupIncludesImages = false
                },
                onCreatePlainBackup = {
                    val name = "any-recording-backup.json"
                    val tree = backupTreeUri
                    if (tree == null) {
                        viewModel.reportError("目录不可用，请授权 Download")
                    } else runCatching {
                        val uri = createTreeDocumentUri(context, tree, name, "application/json")
                        context.contentResolver.openOutputStream(uri)?.let(viewModel::exportPlainBackup) ?: error("目录不可写")
                    }.onFailure { viewModel.reportError("备份目录不可写，请重新选择保存位置") }
                },
                backupLocation = if (backupTreeUri == null) "目录不可用，请授权 Download" else PUBLIC_BACKUP_DISPLAY_PATH,
                onChooseBackupLocation = { treePicker.launch(null) },
                onOpenBackup = { password ->
                    pendingBackupPassword = password
                    backupImport.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                },
                onImport = { mode ->
                    backupRestorePlan?.let { plan ->
                        viewModel.importBackup(plan, mode) { backupPreview = null; backupRestorePlan = null; navController.popBackStack() }
                    } ?: backupPreview?.let { snapshot ->
                        viewModel.importBackup(snapshot, mode) { backupPreview = null; navController.popBackStack() }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable("folders") {
            FolderScreen(
                folders = folders,
                onAdd = { name, password -> viewModel.addFolder(name, password) },
                onSaveFolder = viewModel::saveFolderSettings,
                onDelete = viewModel::deleteFolder,
                onMove = { folder, targetIndex ->
                    val reordered = folders.toMutableList().apply {
                        val oldIndex = indexOfFirst { it.id == folder.id }
                        if (oldIndex >= 0) {
                            val moved = removeAt(oldIndex)
                            add(targetIndex.coerceIn(0, size), moved)
                        }
                    }
                    viewModel.reorderFolders(reordered)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable("scanner") {
            QrScannerScreen(
                onBack = { navController.popBackStack() },
                onDetected = { raw ->
                    runCatching { AppNoteQrCodec.decode(raw) }
                        .onSuccess { qrImportPayload = it; navController.navigate("qr-import") }
                        .onFailure {
                            runCatching { com.example.any_recording.data.BillBundleQrCodec.decode(raw) }
                                .onSuccess { payload -> billBundleQrImportPayload = payload; navController.navigate("bill-bundle-qr-import") }
                                .onFailure {
                                    runCatching { com.example.any_recording.data.AppBillQrCodec.decode(raw) }
                                        .onSuccess { payload -> billQrImportPayload = payload; navController.navigate("bill-qr-import") }
                                        .onFailure { viewModel.reportError("不是有效的随手记二维码"); navController.popBackStack() }
                                }
                        }
                },
                onInvalid = viewModel::reportError
            )
        }
        composable("qr-import") {
            qrImportPayload?.let { payload ->
                QrImportPreviewScreen(
                    payload = payload,
                    usedImports = qrImportUsageRepository.usedImports(AppNoteQrCodec.MAGIC, payload.shareId),
                    remainingImports = qrImportUsageRepository.remainingImports(AppNoteQrCodec.MAGIC, payload.shareId, payload.maxImports),
                    onBack = { navController.popBackStack() }
                ) {
                    if (!qrImportUsageRepository.canImport(AppNoteQrCodec.MAGIC, payload.shareId, payload.maxImports)) {
                        viewModel.reportError("当前设备对此二维码的导入次数已达上限")
                        return@QrImportPreviewScreen
                    }
                    viewModel.importQr(payload) { recordId ->
                        qrImportUsageRepository.consumeAfterSuccess(AppNoteQrCodec.MAGIC, payload.shareId, payload.maxImports)
                        qrImportPayload = null
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && payload.reminderEnabled
                        ) viewModel.reportError("便签已导入，但未获得通知权限，提醒可能不会显示。")
                        navController.navigate("detail/$recordId") { popUpTo("home") }
                    }
                }
            }
        }
        composable("bill-bundle-qr-import") {
            billBundleQrImportPayload?.let { payload ->
                com.example.any_recording.ui.home.BillBundleQrImportPreviewScreen(payload, qrImportUsageRepository.usedImports(com.example.any_recording.data.BillBundleQrCodec.MAGIC, payload.shareId), qrImportUsageRepository.remainingImports(com.example.any_recording.data.BillBundleQrCodec.MAGIC, payload.shareId, payload.maxImports), { navController.popBackStack() }) {
                    if (!qrImportUsageRepository.canImport(com.example.any_recording.data.BillBundleQrCodec.MAGIC, payload.shareId, payload.maxImports)) { viewModel.reportError("当前设备对此二维码的导入次数已达上限"); return@BillBundleQrImportPreviewScreen }
                    viewModel.importBillBundleQr(payload) { qrImportUsageRepository.consumeAfterSuccess(com.example.any_recording.data.BillBundleQrCodec.MAGIC, payload.shareId, payload.maxImports); billBundleQrImportPayload = null; navController.navigateToTopLevel("billing") }
                }
            }
        }
        composable("bill-qr-import") {
            billQrImportPayload?.let { payload ->
                com.example.any_recording.ui.home.BillQrImportPreviewScreen(payload, qrImportUsageRepository.usedImports(com.example.any_recording.data.AppBillQrCodec.MAGIC, payload.shareId), qrImportUsageRepository.remainingImports(com.example.any_recording.data.AppBillQrCodec.MAGIC, payload.shareId, payload.maxImports), { navController.popBackStack() }) {
                    if (!qrImportUsageRepository.canImport(com.example.any_recording.data.AppBillQrCodec.MAGIC, payload.shareId, payload.maxImports)) { viewModel.reportError("当前设备对此二维码的导入次数已达上限"); return@BillQrImportPreviewScreen }
                    viewModel.importBillQr(payload) { qrImportUsageRepository.consumeAfterSuccess(com.example.any_recording.data.AppBillQrCodec.MAGIC, payload.shareId, payload.maxImports); billQrImportPayload = null; navController.navigateToTopLevel("billing") }
                }
            }
        }
        composable("detail/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val record by viewModel.record(id).collectAsStateWithLifecycle(null)
            val fields by viewModel.fields(id).collectAsStateWithLifecycle(emptyList())
            val imageUris by viewModel.recordImages(id).collectAsStateWithLifecycle(emptyList())
            record?.let { current ->
                if (viewModel.isRecordAccessible(current)) {
                    NoteDetailScreen(current, fields, imageUris, folders.firstOrNull { it.id == current.folderId }?.name, qrDefaultMaxImports, { navController.popBackStack() }, { navController.navigate("edit/${current.id}") }, { pendingDelete = current })
                } else {
                    LockedRecordPlaceholder(
                        onUnlock = { requestRecordAccess(current) {} },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
        composable("edit/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val existing by viewModel.record(id).collectAsStateWithLifecycle(null)
            val fields by viewModel.fields(id).collectAsStateWithLifecycle(emptyList())
            val imageUris by viewModel.recordImages(id).collectAsStateWithLifecycle(emptyList())
            val pickedImageUris by entry.savedStateHandle.getStateFlow(IMAGE_URIS_KEY, arrayListOf<String>()).collectAsStateWithLifecycle()
            val initialRecord = existing ?: Record()
            EditScreen(
                initialRecord,
                fields,
                imageUris,
                folders,
                pickedImageUris,
                { imagePicker.launch(arrayOf("image/*")) },
                { name, password, onCreated -> viewModel.addFolder(name, password, onCreated) },
                { record, customFields, savedImageUris ->
                    if (record.reminderEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.save(record, customFields, savedImageUris) { _ -> navController.popBackStack() }
                    }
                },
                operationState == RecordOperationState.InProgress,
                { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun HomeRoute(
    records: List<Record>,
    folders: List<Folder>,
    filter: RecordFilter,
    isFavorites: Boolean,
    browserEnabled: Boolean,
    navController: NavHostController,
    viewModel: RecordViewModel,
    onRecordUnlockRequest: (Record) -> Unit,
    onFolderUnlockRequest: (Folder) -> Unit,
    appearanceSettings: com.example.any_recording.data.RecordAppearanceSettings,
    onScan: () -> Unit,
    onImport: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("home_preferences", android.content.Context.MODE_PRIVATE) }
    val recordImages by viewModel.recordImages.collectAsStateWithLifecycle()
    var gridMode by remember { mutableStateOf(preferences.getBoolean("grid_mode", false)) }
    HomeScreen(
        records = filter.apply(records), folders = folders, filter = filter, recordImages = recordImages,
        gridMode = gridMode,
        onGridModeChange = { gridMode = it; preferences.edit().putBoolean("grid_mode", it).apply() },
        onFilterChange = { updated -> viewModel.updateFilter { updated.copy(favoritesOnly = isFavorites) } },
        onAdd = { navController.navigate("edit/0") }, onFolders = { navController.navigate("folders") }, onDetail = { navController.navigate("detail/${it.id}") },
        onToggleFavorite = { viewModel.save(it.copy(favorite = !it.favorite)) },
        onTogglePinned = viewModel::togglePinned,
        isRecordAccessible = viewModel::isRecordAccessible,
        isRecordLockUnlocked = viewModel::isRecordUnlocked,
        onUnlockRequest = onRecordUnlockRequest,
        onFolderUnlockRequest = onFolderUnlockRequest,
        onNavigateToNotes = { navController.navigateToTopLevel("home") },
        onNavigateToFavorites = { navController.navigateToTopLevel("favorites") }, onNavigateToTodo = { navController.navigateToTopLevel("todo") },
        onNavigateToBilling = { navController.navigateToTopLevel("billing") },
        onNavigateToSettings = { navController.navigateToTopLevel("settings") },
        onImport = onImport,
        onScan = onScan,
        browserEnabled = browserEnabled,
        onNavigateToBrowser = { navController.navigateToTopLevel("browser") },
        onBatchDelete = viewModel::delete,
        isFavoritesScreen = isFavorites,
        favoriteBackgroundColor = appearanceSettings.favoriteColor,
        pinnedBackgroundColor = appearanceSettings.pinnedColor,
        regularBackgroundColor = appearanceSettings.regularColor,
        folderSwipeDirection = appearanceSettings.folderSwipeDirection
    )
}

@Composable
private fun LockedRecordPlaceholder(onUnlock: () -> Unit, onBack: () -> Unit) {
    AlertDialog(
        onDismissRequest = onBack,
        title = { Text("便签已锁定") },
        text = { Text("此便签或其所在文件夹已启用访问锁。") },
        confirmButton = { TextButton(onClick = onUnlock) { Text("解锁") } },
        dismissButton = { TextButton(onClick = onBack) { Text("返回") } }
    )
}

private fun androidx.navigation.NavController.navigateToTopLevel(route: String) {
    navigate(route) { popUpTo(graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }
}
