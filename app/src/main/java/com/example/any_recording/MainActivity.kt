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
import com.example.any_recording.data.EncryptedBackupCodec
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.ui.home.AboutScreen
import com.example.any_recording.ui.home.BackupScreen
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
        setContent { AnyrecordingTheme { RecordApp(notificationRecordId = notificationRecordId(intent)) } }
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
fun RecordApp(viewModel: RecordViewModel = viewModel(), notificationRecordId: Long? = null) {
    val navController = rememberNavController()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val todos by viewModel.todos.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val operationState by viewModel.operationState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Record?>(null) }
    val context = LocalContext.current
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var backupPreview by remember { mutableStateOf<BackupSnapshot?>(null) }
    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = pendingBackupPassword
        if (uri != null && password != null) context.contentResolver.openOutputStream(uri)?.use { viewModel.exportBackup(it, password.toCharArray()) }
        pendingBackupPassword = null
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val password = pendingBackupPassword
        if (uri != null && password != null) {
            runCatching { context.contentResolver.openInputStream(uri)?.use { BackupJsonCodec.decode(EncryptedBackupCodec.read(it, password.toCharArray())) } ?: error("无法读取备份文件") }
                .onSuccess { backupPreview = it }
                .onFailure { viewModel.reportError(it.message ?: "无法读取备份") }
        }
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

    NavHost(navController, startDestination = "home") {
        composable("home") {
            val filter by viewModel.currentFilter.collectAsStateWithLifecycle()
            HomeRoute(records, folders, filter.copy(favoritesOnly = false), false, navController, viewModel)
        }
        composable("favorites") {
            val filter by viewModel.currentFilter.collectAsStateWithLifecycle()
            HomeRoute(records, folders, filter.copy(favoritesOnly = true), true, navController, viewModel)
        }
        composable("todo") {
            TodoScreen(todos, viewModel::toggleTodo, { navController.navigate("detail/${it.id}") }, { navController.navigateToTopLevel("home") }, { navController.navigateToTopLevel("favorites") }, { navController.navigateToTopLevel("settings") })
        }
        composable("settings") {
            SettingsScreen(
                onFolders = { navController.navigate("folders") },
                onBackup = { navController.navigate("backup") },
                onAbout = { navController.navigate("about") },
                onNavigateToNotes = { navController.navigateToTopLevel("home") },
                onNavigateToFavorites = { navController.navigateToTopLevel("favorites") },
                onNavigateToTodo = { navController.navigateToTopLevel("todo") }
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
            BackupScreen(backupPreview, { password -> pendingBackupPassword = password; backupExport.launch("any-recording-backup.anyrecording") }, { password -> pendingBackupPassword = password; backupImport.launch(arrayOf("application/octet-stream", "*/*")) }, { mode -> backupPreview?.let { snapshot -> viewModel.importBackup(snapshot, mode) { backupPreview = null; navController.popBackStack() } } }, { navController.popBackStack() })
        }
        composable("folders") { FolderScreen(folders, viewModel::addFolder, viewModel::renameFolder, viewModel::deleteFolder) { navController.popBackStack() } }
        composable("detail/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val record by viewModel.record(id).collectAsStateWithLifecycle(null)
            val fields by viewModel.fields(id).collectAsStateWithLifecycle(emptyList())
            record?.let { current -> NoteDetailScreen(current, fields, { navController.popBackStack() }, { navController.navigate("edit/${current.id}") }, { pendingDelete = current }) }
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
private fun HomeRoute(records: List<Record>, folders: List<Folder>, filter: RecordFilter, isFavorites: Boolean, navController: NavHostController, viewModel: RecordViewModel) {
    HomeScreen(
        records = filter.apply(records), folders = folders, filter = filter,
        onFilterChange = { updated -> viewModel.updateFilter { updated.copy(favoritesOnly = isFavorites) } },
        onAdd = { navController.navigate("edit/0") }, onFolders = { navController.navigate("folders") }, onDetail = { navController.navigate("detail/${it.id}") },
        onToggleFavorite = { viewModel.save(it.copy(favorite = !it.favorite)) }, onNavigateToNotes = { navController.navigateToTopLevel("home") },
        onNavigateToFavorites = { navController.navigateToTopLevel("favorites") }, onNavigateToTodo = { navController.navigateToTopLevel("todo") },
        onNavigateToSettings = { navController.navigateToTopLevel("settings") }, isFavoritesScreen = isFavorites
    )
}

private fun androidx.navigation.NavController.navigateToTopLevel(route: String) {
    navigate(route) { popUpTo(graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }
}
