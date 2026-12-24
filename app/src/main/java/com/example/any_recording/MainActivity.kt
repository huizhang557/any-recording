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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.any_recording.data.Record
import com.example.any_recording.ui.home.FolderScreen
import com.example.any_recording.ui.home.HomeScreen
import com.example.any_recording.ui.home.NoteDetailScreen
import com.example.any_recording.ui.home.SettingsScreen
import com.example.any_recording.ui.home.TodoScreen
import com.example.any_recording.ui.record.EditScreen
import com.example.any_recording.ui.theme.AnyrecordingTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnyrecordingTheme {
                RecordApp()
            }
        }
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
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { selectedUri ->
            navController.currentBackStackEntry
                ?.savedStateHandle
                ?.set("imageUri", selectedUri.toString())
        }
    }

    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除便签？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(record)
                        pendingDelete = null
                        navController.popBackStack()
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            }
        )
    }

    (operationState as? RecordOperationState.Error)?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearOperationError,
            text = { Text(error.message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearOperationError) {
                    Text("确定")
                }
            }
        )
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            val filter by viewModel.currentFilter.collectAsStateWithLifecycle()
            HomeScreen(
                records = records,
                folders = folders,
                filter = filter,
                onFilterChange = { updatedFilter ->
                    viewModel.updateFilter { updatedFilter }
                },
                onAdd = { navController.navigate("edit/0") },
                onFolders = { navController.navigate("folders") },
                onDetail = { record -> navController.navigate("detail/${record.id}") },
                onToggleFavorite = { record ->
                    viewModel.save(record.copy(favorite = !record.favorite))
                },
                onNavigateToTodo = { navController.navigateToTopLevel("todo") },
                onNavigateToSettings = { navController.navigateToTopLevel("settings") }
            )
        }
        composable("todo") {
            TodoScreen(
                records = todos,
                onToggle = viewModel::toggleTodo,
                onDetail = { record -> navController.navigate("detail/${record.id}") },
                onNavigateToNotes = { navController.navigateToTopLevel("home") },
                onNavigateToSettings = { navController.navigateToTopLevel("settings") }
            )
        }
        composable("settings") {
            SettingsScreen(
                onFolders = { navController.navigate("folders") },
                onNavigateToNotes = { navController.navigateToTopLevel("home") },
                onNavigateToTodo = { navController.navigateToTopLevel("todo") }
            )
        }
        composable("folders") {
            FolderScreen(
                folders = folders,
                onAdd = viewModel::addFolder,
                onRename = viewModel::renameFolder,
                onDelete = viewModel::deleteFolder,
                onBack = { navController.popBackStack() }
            )
        }
        composable("detail/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val record by viewModel.record(id).collectAsStateWithLifecycle(null)
            val fields by viewModel.fields(id).collectAsStateWithLifecycle(emptyList())
            record?.let { currentRecord ->
                NoteDetailScreen(
                    record = currentRecord,
                    fields = fields,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("edit/${currentRecord.id}") },
                    onDelete = { pendingDelete = currentRecord }
                )
            }
        }
        composable("edit/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val savedImageUri = navController.currentBackStackEntry
                ?.savedStateHandle
                ?.get<String>("imageUri")
            val existing by viewModel.record(id).collectAsStateWithLifecycle(null)
            val fields by viewModel.fields(id).collectAsStateWithLifecycle(emptyList())
            val initialRecord = (existing ?: Record()).let { record ->
                if (savedImageUri != null) record.copy(imageUri = savedImageUri) else record
            }
            EditScreen(
                initial = initialRecord,
                initialFields = fields,
                folders = folders,
                onPickImage = { imagePicker.launch(arrayOf("image/*")) },
                onSave = { record, customFields ->
                    viewModel.save(record, customFields) {
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
    }
}

private fun androidx.navigation.NavController.navigateToTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
