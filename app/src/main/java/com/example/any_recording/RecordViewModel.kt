package com.example.any_recording

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.any_recording.data.BackupImportMode
import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordDatabase
import com.example.any_recording.data.RecordField
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface RecordOperationState {
    data object Idle : RecordOperationState
    data object InProgress : RecordOperationState
    data class Error(val message: String) : RecordOperationState
}

class RecordViewModel(app: Application) : AndroidViewModel(app) {
    private val database = RecordDatabase.get(app)
    private val repository = RecordRepository(database)
    private val filter = MutableStateFlow(RecordFilter())
    val currentFilter: StateFlow<RecordFilter> = filter.asStateFlow()
    val folders = repository.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val allRecords = repository.records.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val records = combine(allRecords, filter) { records, currentFilter -> currentFilter.apply(records) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val todos = allRecords.map { records ->
        records.filter { record -> record.isTodo }
            .sortedWith(compareBy<Record> { it.todoCompleted }.thenBy { it.dueAt ?: Long.MAX_VALUE }.thenByDescending { it.pinned })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _operationState = MutableStateFlow<RecordOperationState>(RecordOperationState.Idle)
    val operationState: StateFlow<RecordOperationState> = _operationState.asStateFlow()

    fun record(id: Long) = repository.record(id)
    fun fields(id: Long) = repository.fields(id)
    fun updateFilter(transform: (RecordFilter) -> RecordFilter) { filter.value = transform(filter.value) }

    fun save(record: Record, fields: List<RecordField> = emptyList(), onSuccess: (() -> Unit)? = null) = runOperation {
        val savedRecord = repository.save(record.copy(updatedAt = System.currentTimeMillis()), fields)
        ReminderScheduler.sync(getApplication(), savedRecord)
        onSuccess?.invoke()
    }

    fun delete(record: Record) = runOperation {
        ReminderScheduler.cancel(getApplication(), record.id)
        repository.delete(record)
    }

    fun toggleTodo(record: Record) = save(
        record.copy(
            todoCompleted = !record.todoCompleted,
            reminderCompleted = if (!record.todoCompleted) true else record.reminderCompleted
        )
    )
    fun addFolder(name: String) = runOperation {
        if (name.isBlank()) error("文件夹名称不能为空")
        repository.addFolder(name, folders.value.size)
    }
    fun renameFolder(folder: Folder, name: String) = runOperation {
        if (name.isBlank()) error("文件夹名称不能为空")
        repository.renameFolder(folder, name)
    }
    fun deleteFolder(folder: Folder) = runOperation { repository.deleteFolder(folder.id) }
    fun exportBackup(output: java.io.OutputStream, password: CharArray, onSuccess: (() -> Unit)? = null) = runOperation {
        com.example.any_recording.data.EncryptedBackupCodec.write(output, com.example.any_recording.data.BackupJsonCodec.encode(repository.snapshot()), password)
        onSuccess?.invoke()
    }
    suspend fun backupSnapshot(): BackupSnapshot = repository.snapshot()
    fun importBackup(snapshot: BackupSnapshot, mode: BackupImportMode, onSuccess: (() -> Unit)? = null) = runOperation {
        val imported = repository.import(snapshot, mode)
        imported.forEach { ReminderScheduler.sync(getApplication(), it) }
        onSuccess?.invoke()
    }
    fun clearOperationError() { _operationState.value = RecordOperationState.Idle }
    fun reportError(message: String) { _operationState.value = RecordOperationState.Error(message) }

    private fun runOperation(block: suspend () -> Unit) {
        if (_operationState.value == RecordOperationState.InProgress) return
        viewModelScope.launch {
            _operationState.value = RecordOperationState.InProgress
            try {
                block()
                _operationState.value = RecordOperationState.Idle
            } catch (exception: Exception) {
                _operationState.value = RecordOperationState.Error(exception.message ?: "操作失败，请重试")
            }
        }
    }
}
