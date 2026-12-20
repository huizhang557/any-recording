package com.example.any_recording

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordType
import com.example.any_recording.ui.home.HomeScreen
import com.example.any_recording.ui.home.RemindersScreen
import com.example.any_recording.ui.record.EditScreen
import com.example.any_recording.ui.theme.AnyrecordingTheme
import com.example.any_recording.ui.type.TypeScreen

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
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val operationState by viewModel.operationState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Record?>(null) }
    var pendingReminderSave by remember { mutableStateOf<Record?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun savePendingReminder() {
        val record = pendingReminderSave ?: return
        viewModel.save(record) {
            navController.popBackStack("home", false)
        }
        pendingReminderSave = null
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDenied = !granted
        savePendingReminder()
    }

    fun saveFromEdit(record: Record) {
        val needsPermission = record.reminderEnabled &&
            record.dueAt != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED

        if (needsPermission) {
            pendingReminderSave = record
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.save(record) {
                navController.popBackStack("home", false)
            }
        }
    }

    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_record_title)) },
            text = { Text(stringResource(R.string.delete_record_message, record.title)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.delete(record)
                    pendingDelete = null
                }) {
                    Text(stringResource(R.string.delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (permissionDenied) {
        AlertDialog(
            onDismissRequest = { permissionDenied = false },
            text = { Text(stringResource(R.string.notification_permission_denied)) },
            confirmButton = {
                TextButton(onClick = { permissionDenied = false }) {
                    Text(stringResource(R.string.confirm))
                }
            }
        )
    }

    (operationState as? RecordOperationState.Error)?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearOperationError,
            text = { Text(stringResource(error.messageResId)) },
            confirmButton = {
                TextButton(onClick = viewModel::clearOperationError) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            val currentFilter by viewModel.currentFilter.collectAsStateWithLifecycle()
            HomeScreen(
                records = records,
                filter = currentFilter,
                onFilterChange = { updated -> viewModel.updateFilter { updated } },
                onAdd = { navController.navigate("types") },
                onReminders = { navController.navigate("reminders") },
                onEdit = { navController.navigate("edit/${it.id}") },
                onDelete = { pendingDelete = it },
                onToggleFavorite = { viewModel.save(it.copy(favorite = !it.favorite)) },
                onTogglePinned = { viewModel.save(it.copy(pinned = !it.pinned)) }
            )
        }
        composable("reminders") {
            RemindersScreen(
                records = reminders,
                onComplete = viewModel::markReminderComplete,
                onPostpone = viewModel::postpone,
                onRenew = viewModel::renew,
                onBack = { navController.popBackStack() }
            )
        }
        composable("types") {
            TypeScreen { type ->
                navController.navigate("edit/0?type=${type.id}")
            }
        }
        composable("edit/{id}?type={type}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            val type = RecordType.fromId(entry.arguments?.getString("type").orEmpty())
            val existing = records.firstOrNull { it.id == id }
            EditScreen(
                initial = existing ?: Record(type = type.id, title = ""),
                onSave = ::saveFromEdit,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
