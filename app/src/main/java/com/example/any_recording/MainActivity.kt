package com.example.any_recording

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.any_recording.data.BackupJsonCodec
import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.data.BrowserPreferences
import com.example.any_recording.data.EncryptedBackupCodec
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordAppearancePreferences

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
import com.example.any_recording.ui.home.SettingsScreen
import com.example.any_recording.ui.home.TodoScreen
import com.example.any_recording.ui.record.EditScreen
import com.example.any_recording.ui.theme.AnyrecordingTheme

private const val IMAGE_URI_KEY = "imageUri"

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_OPEN_RECORD = "com.example.any_recording.action.OPEN_RECORD"
        const val EXTRA_RECORD_ID = "record_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ThemedRecordApp(notificationRecordId = notificationRecordId(intent)) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun notificationRecordId(intent: android.content.Intent): Long? =
        intent.takeIf { it.action == ACTION_OPEN_RECORD }
            ?.getLongExtra(EXTRA_RECORD_ID, 0L)
            ?.takeIf { it != 0L }
}

@Composable
private fun ThemedRecordApp(viewModel: RecordViewModel = viewModel(), notificationRecordId: Long? = null) {
    val context = LocalContext.current
    val appearancePreferences = remember(context) { RecordAppearancePreferences(context) }
    val appearanceSettings by appearancePreferences.changes().collectAsStateWithLifecycle(appearancePreferences.current())
    AnyrecordingTheme(appBackgroundColor = appearanceSettings.appBackgroundColor) {
        RecordApp(viewModel = viewModel, notificationRecordId = notificationRecordId)
    }
}

@Composable
fun RecordApp(viewModel: RecordViewModel = viewModel(), notificationRecordId: Long? = null) {
    val navController = rememberNavController()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val todos by viewModel.todos.collectAsStateWithLifecycle()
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
    val browserPreferences = remember(context) { BrowserPreferences(context) }
    val browserSettings by browserPreferences.changes().collectAsStateWithLifecycle(browserPreferences.current())
    val appearancePreferences = remember(context) { RecordAppearancePreferences(context) }
    val appearanceSettings by appearancePreferences.changes().collectAsStateWithLifecycle(appearancePreferences.current())
    var pendingEncryptedImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var encryptedImportPassword by remember { mutableStateOf("") }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var backupPreview by remember { mutableStateOf<BackupSnapshot?>(null) }
    val encryptedBackupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = pendingBackupPassword
        if (uri != null && password != null) context.contentResolver.openOutputStream(uri)?.let { viewModel.exportBackup(it, password.toCharArray()) }
        pendingBackupPassword = null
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
                        runCatching { BackupJsonCodec.decode(EncryptedBackupCodec.read(bytes.inputStream(), pendingBackupPassword!!.toCharArray())) }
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
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { navController.currentBackStackEntry?.savedStateHandle?.set(IMAGE_URI_KEY, it.toString()) }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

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
    (operationState as? RecordOperationState.Error)?.let { error ->
        AlertDialog(onDismissRequest = viewModel::clearOperationError, text = { Text(error.message) }, confirmButton = { TextButton(onClick = viewModel::clearOperationError) { Text("确定") } })
    }

    pendingEncryptedImportBytes?.let { encryptedBytes ->
        AlertDialog(
            onDismissRequest = { pendingEncryptedImportBytes = null },
            title = { Text("输入备份密码") },
            text = { androidx.compose.material3.OutlinedTextField(encryptedImportPassword, { encryptedImportPassword = it }, label = { Text("备份密码") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true) },
            confirmButton = {
                TextButton(
                    enabled = encryptedImportPassword.length >= 8,
                    onClick = {
                        runCatching { BackupJsonCodec.decode(EncryptedBackupCodec.read(encryptedBytes.inputStream(), encryptedImportPassword.toCharArray())) }
                            .onSuccess { backupPreview = it; pendingEncryptedImportBytes = null }
                            .onFailure { viewModel.reportError(it.message ?: "无法读取备份") }
                    }
                ) { Text("读取") }
            },
            dismissButton = { TextButton(onClick = { pendingEncryptedImportBytes = null }) { Text("取消") } }
        )
    }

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
                appearanceSettings = appearanceSettings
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
                appearanceSettings = appearanceSettings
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
                browserSettings.enabled,
                { navController.navigateToTopLevel("browser") },
                { navController.navigateToTopLevel("settings") }
            )
        }
        composable("browser") {
            BrowserScreen(browserSettings.url) { navController.navigateToTopLevel("home") }
        }
        composable("settings") {
            SettingsScreen(
                browserSettings = browserSettings,
                onBrowserSettingsChange = browserPreferences::update,
                onOpenBrowser = { navController.navigateToTopLevel("browser") },
                onFolders = { navController.navigate("folders") },
                onBackup = { navController.navigate("backup") },
                onAbout = { navController.navigate("about") },
                onNavigateToNotes = { navController.navigateToTopLevel("home") },
                onNavigateToFavorites = { navController.navigateToTopLevel("favorites") },
                onNavigateToTodo = { navController.navigateToTopLevel("todo") },
                onNavigateToBrowser = { navController.navigateToTopLevel("browser") },
                favoriteColor = appearanceSettings.favoriteColor,
                pinnedColor = appearanceSettings.pinnedColor,
                regularColor = appearanceSettings.regularColor,
                onFavoriteColorChange = appearancePreferences::updateFavoriteColor,
                onPinnedColorChange = appearancePreferences::updatePinnedColor,
                onRegularColorChange = appearancePreferences::updateRegularColor,
                appBackgroundColor = appearanceSettings.appBackgroundColor,
                onAppBackgroundColorChange = appearancePreferences::updateAppBackgroundColor

            )
        }
        composable("reminder-settings") {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { navController.popBackStack() },
                title = { Text("提醒设置") },
                text = { Text("提醒由每条便签的到期时间和提前提醒设置控制，并通过本机通知发送。全局设置不会覆盖已有便签提醒。") },
                confirmButton = { TextButton(onClick = { navController.popBackStack() }) { Text("知道了") } }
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
                onCreateEncryptedBackup = { password ->
                    pendingBackupPassword = password
                    encryptedBackupExport.launch("any-recording-backup.anyrecording")
                },
                onCreatePlainBackup = { plainBackupExport.launch("any-recording-backup.json") },
                onOpenBackup = { password ->
                    pendingBackupPassword = password
                    backupImport.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                },
                onImport = { mode -> backupPreview?.let { snapshot -> viewModel.importBackup(snapshot, mode) { backupPreview = null; navController.popBackStack() } } },
                onBack = { navController.popBackStack() }
            )
        }
        composable("folders") {
            FolderScreen(
                folders = folders,
                onAdd = viewModel::addFolder,
                onSaveFolder = viewModel::saveFolderSettings,
                onDelete = viewModel::deleteFolder,
                onMove = { folder, targetIndex ->
                    val reordered = folders.toMutableList().apply {
                        remove(folder)
                        add(targetIndex, folder)
                    }
                    viewModel.reorderFolders(reordered)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable("detail/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val record by viewModel.record(id).collectAsStateWithLifecycle(null)
            val fields by viewModel.fields(id).collectAsStateWithLifecycle(emptyList())
            record?.let { current ->
                if (viewModel.isRecordAccessible(current)) {
                    NoteDetailScreen(current, fields, { navController.popBackStack() }, { navController.navigate("edit/${current.id}") }, { pendingDelete = current }, { viewModel.togglePinned(current) })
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
            val pickedImageUri by entry.savedStateHandle.getStateFlow<String?>(IMAGE_URI_KEY, null).collectAsStateWithLifecycle()
            val initialRecord = existing ?: Record()
            EditScreen(
                initialRecord,
                fields,
                folders,
                pickedImageUri,
                { imagePicker.launch(arrayOf("image/*")) },
                { record, customFields ->
                    if (record.reminderEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.save(record, customFields) { navController.popBackStack() }
                },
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
    appearanceSettings: com.example.any_recording.data.RecordAppearanceSettings
) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("home_preferences", android.content.Context.MODE_PRIVATE) }
    var gridMode by remember { mutableStateOf(preferences.getBoolean("grid_mode", false)) }
    HomeScreen(
        records = filter.apply(records), folders = folders, filter = filter,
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
        onNavigateToSettings = { navController.navigateToTopLevel("settings") },
        browserEnabled = browserEnabled,
        onNavigateToBrowser = { navController.navigateToTopLevel("browser") },
        onBatchDelete = viewModel::delete,
        onReminderSettings = { navController.navigate("reminder-settings") },
        isFavoritesScreen = isFavorites,
        favoriteBackgroundColor = appearanceSettings.favoriteColor,
        pinnedBackgroundColor = appearanceSettings.pinnedColor,
        regularBackgroundColor = appearanceSettings.regularColor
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
