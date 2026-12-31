package com.example.any_recording

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.any_recording.data.ImagePersistenceManager
import com.example.any_recording.data.ImportSummary
import com.example.any_recording.data.BackupImportMode
import com.example.any_recording.data.BillCategory
import com.example.any_recording.data.BillRecord
import com.example.any_recording.data.BillRepository
import com.example.any_recording.data.AppBillQrPayload
import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordDatabase
import com.example.any_recording.data.RecordField
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordRepository
import com.example.any_recording.data.MAX_PINNED_RECORDS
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

sealed interface BillImportState {
    data object Idle : BillImportState
    data object InProgress : BillImportState
    data class Success(val summary: ImportSummary) : BillImportState
    data class Error(val message: String) : BillImportState
}

class RecordViewModel(app: Application) : AndroidViewModel(app) {
    private val database = RecordDatabase.get(app)
    private val repository = RecordRepository(database)
    private val imageStorage = ImagePersistenceManager(app)
    private val billRepository = BillRepository(database)
    private val unlocks = com.example.any_recording.data.SessionUnlocks()
    private val filter = MutableStateFlow(RecordFilter())
    val currentFilter: StateFlow<RecordFilter> = filter.asStateFlow()
    val folders = repository.folders.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bills = billRepository.bills.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val billCategories = billRepository.categories.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val allRecords = repository.records.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recordImages = repository.allImages.map { images -> images.groupBy { it.recordId }.mapValues { (_, values) -> values.map { it.imageUri } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val records = combine(allRecords, filter) { records, currentFilter -> currentFilter.apply(records) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val todos = allRecords.map { records ->
        records.filter { record -> record.isTodo }
            .sortedWith(compareBy<Record> { it.todoCompleted }.thenBy { it.dueAt ?: Long.MAX_VALUE }.thenByDescending { it.pinned })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _operationState = MutableStateFlow<RecordOperationState>(RecordOperationState.Idle)
    val operationState: StateFlow<RecordOperationState> = _operationState.asStateFlow()
    private val _billImportState = MutableStateFlow<BillImportState>(BillImportState.Idle)
    val billImportState: StateFlow<BillImportState> = _billImportState.asStateFlow()

    fun record(id: Long) = repository.record(id)
    fun fields(id: Long) = repository.fields(id)
    fun recordImages(id: Long) = repository.recordImages(id).map { images -> images.map { it.imageUri } }
    fun persistPickedImages(uris: List<Uri>, onSuccess: (List<String>) -> Unit) {
        viewModelScope.launch {
            val stored = mutableListOf<String>()
            try {
                uris.take(9).forEach { stored += imageStorage.copyFrom(it) }
                onSuccess(stored)
            } catch (exception: Exception) {
                stored.forEach(imageStorage::delete)
                reportError(exception.message ?: "图片复制失败，请重试")
            }
        }
    }

    fun parseMarkdownZip(input: java.io.InputStream, onSuccess: (com.example.any_recording.data.MarkdownZipImportPreview) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try { onSuccess(com.example.any_recording.data.MarkdownZipImporter().read(input)) }
            catch (exception: Exception) { reportError(exception.message ?: "Markdown ZIP 解析失败") }
            finally { runCatching { input.close() } }
        }
    }

    fun importMarkdownZip(preview: com.example.any_recording.data.MarkdownZipImportPreview, onSuccess: (Long) -> Unit) = runOperation {
        val createdUris = mutableListOf<String>()
        try {
            val uris = preview.images.map { image ->
                imageStorage.copyPrivateImage(image.bytes.inputStream(), ".${image.entryName.substringAfterLast('.').lowercase()}").also(createdUris::add)
            }
            val document = com.example.any_recording.data.RichTextJsonCodec.decodeOrPlainText(preview.richTextJson, preview.note)
            val importedDocument = com.example.any_recording.data.RichTextImages.appendLegacyAttachments(document, uris)
            val record = repository.save(
                Record(id = 0, title = preview.title, note = importedDocument.plainText(), richTextJson = com.example.any_recording.data.RichTextJsonCodec.encode(importedDocument)),
                imageUris = uris
            )
            syncReminderSafely(record)

            onSuccess(record.id)
        } catch (exception: Exception) {
            createdUris.forEach(imageStorage::delete)
            throw exception
        }
    }

    fun updateFilter(transform: (RecordFilter) -> RecordFilter) { filter.value = transform(filter.value) }

    fun save(record: Record, fields: List<RecordField>? = null, imageUris: List<String>? = null, onSuccess: ((Record) -> Unit)? = null) = runOperation {
        val savedRecord = repository.save(record.copy(updatedAt = System.currentTimeMillis()), fields, imageUris)
        syncReminderSafely(savedRecord)

        onSuccess?.invoke(savedRecord)
    }

    fun togglePinned(record: Record) = runOperation {
        repository.setPinned(record.id, !record.pinned)
    }
    fun pinnedLimit() = MAX_PINNED_RECORDS
    fun delete(record: Record) = runOperation {
        ReminderScheduler.cancel(getApplication(), record.id)
        repository.delete(record)
        imageStorage.cleanupUnreferencedImages(repository.snapshot().records.flatMap { it.imageUris }.toSet())
    }

    fun delete(records: List<Record>) = runOperation {
        records.forEach { record ->
            ReminderScheduler.cancel(getApplication(), record.id)
            repository.delete(record)
        }
        imageStorage.cleanupUnreferencedImages(repository.snapshot().records.flatMap { it.imageUris }.toSet())
    }    fun toggleTodo(record: Record) = save(
        record.copy(
            todoCompleted = !record.todoCompleted,
            reminderCompleted = if (!record.todoCompleted) true else record.reminderCompleted
        )
    )
    fun addFolder(name: String, password: String? = null, onSuccess: ((Long) -> Unit)? = null) = runOperation {
        if (name.isBlank()) error("文件夹名称不能为空")
        val folderId = repository.addFolder(name, folders.value.size, password)
        onSuccess?.invoke(folderId)
    }
    fun renameFolder(folder: Folder, name: String) = runOperation {
        if (name.isBlank()) error("文件夹名称不能为空")
        repository.renameFolder(folder, name)
    }
    fun saveFolderSettings(folder: Folder, name: String, locked: Boolean, password: String?) = runOperation {
        if (name.isBlank()) error("文件夹名称不能为空")
        val activePassword = password?.takeIf { it.isNotBlank() }
        val salt = activePassword?.let { com.example.any_recording.data.AccessLock.salt() }
        val verifier = if (activePassword != null && salt != null) {
            com.example.any_recording.data.AccessLock.verifier(activePassword.toCharArray(), salt)
        } else {
            folder.passwordVerifier.takeIf { locked }
        }
        val passwordSalt = if (activePassword != null) salt else folder.passwordSalt.takeIf { locked }
        repository.updateFolder(folder.copy(name = name.trim(), locked = locked, passwordSalt = passwordSalt, passwordVerifier = verifier))
    }
    fun reorderFolders(folders: List<Folder>) = runOperation { repository.reorderFolders(folders) }
    fun deleteFolder(folder: Folder) = runOperation { repository.deleteFolder(folder.id) }
    fun saveBill(bill: BillRecord, onSuccess: (() -> Unit)? = null, onError: ((String) -> Unit)? = null) = runOperation(
        block = { billRepository.saveBill(bill); onSuccess?.invoke() },
        onError = onError
    )
    fun deleteBill(bill: BillRecord) = runOperation { billRepository.deleteBill(bill) }
    fun addBillCategory(type: String, name: String) = runOperation { billRepository.addCategory(type, name, billCategories.value.count { it.type == type }) }
    fun renameBillCategory(category: BillCategory, name: String) = runOperation { billRepository.renameCategory(category, name) }
    fun deleteBillCategory(category: BillCategory) = runOperation { billRepository.deleteCategory(category) }
    fun reorderBillCategories(categories: List<BillCategory>) = runOperation { billRepository.reorder(categories) }
    fun importBillBundleQr(payload: com.example.any_recording.data.BillBundleQrPayload, onSuccess: ((ImportSummary) -> Unit)? = null) {
        if (_billImportState.value is BillImportState.InProgress) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _billImportState.value = BillImportState.InProgress
            try {
                val summary = billRepository.importBundle(payload)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _billImportState.value = BillImportState.Success(summary)
                    onSuccess?.invoke(summary)
                }
            } catch (exception: Exception) {
                val message = exception.message ?: "账单集合导入失败，请重试"
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { _billImportState.value = BillImportState.Error(message) }
            }
        }
    }
    fun importBillQr(payload: AppBillQrPayload, onSuccess: ((ImportSummary) -> Unit)? = null) {
        if (_billImportState.value is BillImportState.InProgress) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _billImportState.value = BillImportState.InProgress
            try {
                val summary = billRepository.importQr(payload)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _billImportState.value = BillImportState.Success(summary)
                    onSuccess?.invoke(summary)
                }
            } catch (exception: Exception) {
                val message = exception.message ?: "账单导入失败，请重试"
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { _billImportState.value = BillImportState.Error(message) }
            }
        }
    }
    fun clearBillImportState() { _billImportState.value = BillImportState.Idle }
    fun setRecordPassword(record: Record, password: String?) {
        val activePassword = password?.takeIf { it.isNotBlank() }
        val salt = activePassword?.let { com.example.any_recording.data.AccessLock.salt() }
        save(
            record.copy(
                locked = activePassword != null,
                passwordSalt = salt,
                passwordVerifier = if (activePassword != null && salt != null) {
                    com.example.any_recording.data.AccessLock.verifier(activePassword.toCharArray(), salt)
                } else {
                    null
                }
            )
        )
    }
    fun unlockRecord(record: Record, password: String): Boolean = record.passwordSalt != null && record.passwordVerifier != null && com.example.any_recording.data.AccessLock.matches(password.toCharArray(), record.passwordSalt, record.passwordVerifier).also { if (it) unlocks.unlockRecord(record.id) }
    fun isRecordUnlocked(record: Record) = !record.locked || unlocks.isRecordUnlocked(record.id)
    fun setFolderPassword(folder: Folder, password: String?) {
        val activePassword = password?.takeIf { it.isNotBlank() }
        val salt = activePassword?.let { com.example.any_recording.data.AccessLock.salt() }
        runOperation { repository.updateFolderLock(folder.id, activePassword != null, salt, if (activePassword != null && salt != null) com.example.any_recording.data.AccessLock.verifier(activePassword.toCharArray(), salt) else null) }
    }
    fun unlockFolder(folder: Folder, password: String): Boolean = folder.passwordSalt != null && folder.passwordVerifier != null && com.example.any_recording.data.AccessLock.matches(password.toCharArray(), folder.passwordSalt, folder.passwordVerifier).also { if (it) unlocks.unlockFolder(folder.id) }
    fun isFolderUnlocked(folder: Folder) = !folder.locked || unlocks.isFolderUnlocked(folder.id)
    fun isRecordAccessible(record: Record): Boolean = isRecordUnlocked(record) && (record.folderId?.let { id -> folders.value.firstOrNull { it.id == id }?.let(::isFolderUnlocked) } ?: true)
    fun exportPlainBackup(output: java.io.OutputStream, onSuccess: (() -> Unit)? = null, onError: ((String) -> Unit)? = null) = runOperation(onError) { output.use { it.write(com.example.any_recording.data.BackupJsonCodec.encode(repository.snapshot())) }; onSuccess?.invoke() }
    fun exportBackup(output: java.io.OutputStream, password: CharArray, includeImages: Boolean = false, onSuccess: (() -> Unit)? = null, onError: ((String) -> Unit)? = null) = runOperation(onError) {
        output.use { stream ->
            if (includeImages) {
                com.example.any_recording.data.BackupImageContainerCodec.writeEncrypted(stream, repository.snapshot(), imageStorage, password)
            } else {
                com.example.any_recording.data.EncryptedBackupCodec.write(stream, com.example.any_recording.data.BackupJsonCodec.encode(repository.snapshot()), password)
            }
        }
        onSuccess?.invoke()
    }
    suspend fun backupSnapshot(): BackupSnapshot = repository.snapshot()
    fun importBackup(snapshot: BackupSnapshot, mode: BackupImportMode, onSuccess: (() -> Unit)? = null, onError: ((String) -> Unit)? = null) = runOperation(onError) {
        val imported = repository.import(snapshot, mode)
        imported.forEach { record -> syncReminderSafely(record) }
        onSuccess?.invoke()
    }
    fun importBackup(plan: com.example.any_recording.data.BackupImageContainerCodec.RestorePlan, mode: BackupImportMode, onSuccess: (() -> Unit)? = null, onError: ((String) -> Unit)? = null) = runOperation(onError) {
        val createdUris = mutableListOf<String>()
        try {
            val uriByEntry = plan.imageEntries.mapValues { (entry, bytes) ->
                val extension = entry.substringAfterLast('.', "img").let { ".${it}" }
                imageStorage.copyPrivateImage(bytes.inputStream(), extension).also(createdUris::add)
            }
            val importedSnapshot = com.example.any_recording.data.BackupImageContainerCodec.remapSnapshot(plan, uriByEntry)
            val imported = repository.import(importedSnapshot, mode)
            imported.forEach { record -> syncReminderSafely(record) }
            imageStorage.cleanupUnreferencedImages(repository.snapshot().records.flatMap { it.imageUris }.toSet())
            onSuccess?.invoke()
        } catch (exception: Exception) {
            createdUris.forEach(imageStorage::delete)
            throw exception
        }
    }


    fun importQr(payload: com.example.any_recording.data.AppNoteQrPayload, onSuccess: (Long) -> Unit) = runOperation {
        val imported = repository.importQr(payload)
        syncReminderSafely(imported)

        onSuccess(imported.id)
    }
    fun rescheduleAllReminders(onComplete: (() -> Unit)? = null) = runOperation {
        repository.recordsWithReminders().forEach { record ->
            syncReminderSafely(record)

        }
        onComplete?.invoke()
    }
    private fun syncReminderSafely(record: Record) {
        runCatching { ReminderScheduler.sync(getApplication(), record) }
            .onFailure { exception -> Log.e("RecordViewModel", "提醒同步失败，记录 ${record.id} 已保留", exception) }
    }

    fun clearOperationError() { _operationState.value = RecordOperationState.Idle }
    fun reportError(message: String) { _operationState.value = RecordOperationState.Error(message) }

    private fun runOperation(onError: ((String) -> Unit)? = null, block: suspend () -> Unit) {
        if (_operationState.value == RecordOperationState.InProgress) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _operationState.value = RecordOperationState.InProgress
            try {
                block()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { _operationState.value = RecordOperationState.Idle }
            } catch (exception: Exception) {
                val message = exception.message ?: "操作失败，请重试"
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _operationState.value = RecordOperationState.Error(message)
                    onError?.invoke(message)
                }
            }
        }
    }
}
