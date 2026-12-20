package com.example.any_recording

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordDatabase
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface RecordOperationState {
    data object Idle : RecordOperationState
    data object InProgress : RecordOperationState
    data class Error(val messageResId: Int) : RecordOperationState
}

class RecordViewModel(
    app: Application,
    private val repository: RecordRepository = RecordRepository(RecordDatabase.get(app).recordDao())
) : AndroidViewModel(app) {
    private val filter = MutableStateFlow(RecordFilter())
    val currentFilter: StateFlow<RecordFilter> = filter.asStateFlow()
    val records: StateFlow<List<Record>> = combine(repository.records, filter) { records, currentFilter ->
        currentFilter.apply(records)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val reminders: StateFlow<List<Record>> = repository.pendingReminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _operationState = MutableStateFlow<RecordOperationState>(RecordOperationState.Idle)
    val operationState: StateFlow<RecordOperationState> = _operationState.asStateFlow()

    fun updateFilter(transform: (RecordFilter) -> RecordFilter) { filter.value = transform(filter.value) }

    fun save(record: Record, onSuccess: (() -> Unit)? = null) {
        if (_operationState.value == RecordOperationState.InProgress) return
        viewModelScope.launch {
            _operationState.value = RecordOperationState.InProgress
            runCatching { repository.save(record.copy(updatedAt = System.currentTimeMillis())) }
                .onSuccess { saved ->
                    ReminderScheduler.sync(getApplication(), saved)
                    _operationState.value = RecordOperationState.Idle
                    onSuccess?.invoke()
                }.onFailure { _operationState.value = RecordOperationState.Error(R.string.save_failed) }
        }
    }

    fun delete(record: Record) {
        if (_operationState.value == RecordOperationState.InProgress) return
        viewModelScope.launch {
            _operationState.value = RecordOperationState.InProgress
            runCatching { repository.delete(record) }
                .onSuccess {
                    ReminderScheduler.cancel(getApplication(), record.id)
                    _operationState.value = RecordOperationState.Idle
                }.onFailure { _operationState.value = RecordOperationState.Error(R.string.delete_failed) }
        }
    }

    fun markReminderComplete(record: Record) = save(record.copy(reminderCompleted = true, reminderEnabled = false))
    fun postpone(record: Record) = record.dueAt?.let { save(record.copy(dueAt = it + 86_400_000L, reminderCompleted = false)) }
    fun renew(record: Record) = record.dueAt?.let { save(record.copy(dueAt = it + 31_536_000_000L, reminderCompleted = false)) }
    fun clearOperationError() { if (_operationState.value is RecordOperationState.Error) _operationState.value = RecordOperationState.Idle }
}
