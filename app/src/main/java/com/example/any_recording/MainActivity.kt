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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.ui.home.FolderScreen
import com.example.any_recording.ui.home.HomeScreen
import com.example.any_recording.ui.home.NoteDetailScreen
import com.example.any_recording.ui.home.SettingsScreen
import com.example.any_recording.ui.home.TodoScreen
import com.example.any_recording.ui.record.EditScreen
import com.example.any_recording.ui.theme.AnyrecordingTheme

private const val IMAGE_URI_KEY = "imageUri"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AnyrecordingTheme { RecordApp() } }
    }
}

@Composable
fun RecordApp(viewModel: RecordViewModel = viewModel()) {
    val navController = rememberNavController()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val todos by viewModel.todos.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val operationState by viewModel.operationState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Record?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { navController.currentBackStackEntry?.savedStateHandle?.set(IMAGE_URI_KEY, it.toString()) }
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
            SettingsScreen({ navController.navigate("folders") }, { navController.navigateToTopLevel("home") }, { navController.navigateToTopLevel("favorites") }, { navController.navigateToTopLevel("todo") })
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
            EditScreen(initialRecord, fields, folders, pickedImageUri, { imagePicker.launch(arrayOf("image/*")) }, { record, customFields -> viewModel.save(record, customFields) { navController.popBackStack() } }, { navController.popBackStack() })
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
