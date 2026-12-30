package com.example.any_recording.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Entity(tableName = "records")
data class Record(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exportId: String = UUID.randomUUID().toString(),
    val type: String = "note", val title: String = "", val account: String = "", val secret: String = "", val note: String = "",
    val richTextJson: String? = null,
    val favorite: Boolean = false, val updatedAt: Long = System.currentTimeMillis(), val pinned: Boolean = false,
    val dueAt: Long? = null, val reminderEnabled: Boolean = false, val reminderOffsetDays: Int = 0, val reminderCompleted: Boolean = false,
    val folderId: Long? = null, val imageUri: String? = null, val isTodo: Boolean = false, val todoCompleted: Boolean = false,
    val backgroundColorId: String = BackgroundColorId.DEFAULT, val createdAt: Long = System.currentTimeMillis(),
    val locked: Boolean = false, val passwordSalt: String? = null, val passwordVerifier: String? = null
)

object BackgroundColorId {
    const val DEFAULT = "default"; const val PRIMARY = "primary"; const val SECONDARY = "secondary"; const val TERTIARY = "tertiary"
    const val PURPLE = "purple"; const val GREEN = "green"; const val YELLOW = "yellow"; const val BLUE = "blue"
    val presetEntries = listOf(PURPLE, GREEN, YELLOW, BLUE)
    val entries = listOf(DEFAULT, PRIMARY, SECONDARY, TERTIARY) + presetEntries
}

@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exportId: String = UUID.randomUUID().toString(), val name: String, val sortOrder: Int = 0,
    val isSystemPreset: Boolean = false, val locked: Boolean = false, val passwordSalt: String? = null, val passwordVerifier: String? = null
)
@Entity(tableName = "record_fields")
data class RecordField(@PrimaryKey(autoGenerate = true) val id: Long = 0, val recordId: Long, val fieldKey: String, val fieldValue: String, val sensitive: Boolean = false, val sortOrder: Int = 0)

@Entity(tableName = "record_images")
data class RecordImage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordId: Long,
    val imageUri: String,
    val sortOrder: Int = 0
)

@Dao
interface RecordDao {
    @Query("SELECT * FROM records ORDER BY pinned DESC, favorite DESC, updatedAt DESC") fun observeAll(): Flow<List<Record>>
    @Query("SELECT * FROM records WHERE id = :id") fun observe(id: Long): Flow<Record?>
    @Query("SELECT * FROM records WHERE id = :id") suspend fun get(id: Long): Record?
    @Query("SELECT * FROM records") suspend fun getAll(): List<Record>
    @Query("SELECT * FROM records WHERE exportId = :exportId LIMIT 1") suspend fun getByExportId(exportId: String): Record?
    @Query("SELECT * FROM records WHERE pinned = 1 ORDER BY updatedAt ASC") suspend fun getPinnedOldestFirst(): List<Record>
    @Query("UPDATE records SET pinned = 0 WHERE id = :recordId") suspend fun unpin(recordId: Long)
    @Insert suspend fun insert(record: Record): Long
    @Update suspend fun update(record: Record)
    @Delete suspend fun delete(record: Record)
    @Query("DELETE FROM records WHERE id = :recordId") suspend fun deleteRecordById(recordId: Long)
    @Query("DELETE FROM records") suspend fun deleteAll()
    @Query("DELETE FROM record_fields WHERE recordId = :recordId") suspend fun deleteFields(recordId: Long)
    @Query("DELETE FROM record_fields") suspend fun deleteAllFields()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertFields(fields: List<RecordField>)
    @Query("SELECT * FROM record_fields WHERE recordId = :recordId ORDER BY sortOrder, id") fun observeFields(recordId: Long): Flow<List<RecordField>>
    @Query("SELECT * FROM record_fields WHERE recordId = :recordId ORDER BY sortOrder, id") suspend fun getFields(recordId: Long): List<RecordField>
    @Query("SELECT * FROM record_images WHERE recordId = :recordId ORDER BY sortOrder, id") fun observeImages(recordId: Long): Flow<List<RecordImage>>
    @Query("SELECT * FROM record_images WHERE recordId = :recordId ORDER BY sortOrder, id") suspend fun getImages(recordId: Long): List<RecordImage>
    @Query("SELECT * FROM record_images ORDER BY recordId, sortOrder, id") fun observeAllImages(): Flow<List<RecordImage>>
    @Query("DELETE FROM record_images WHERE recordId = :recordId") suspend fun deleteImages(recordId: Long)
    @Query("DELETE FROM record_images") suspend fun deleteAllImages()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertImages(images: List<RecordImage>)
    @Transaction suspend fun saveWithFieldsAndImages(record: Record, fields: List<RecordField>, imageUris: List<String>): Record {
        val normalizedUris = imageUris.filter { it.isNotBlank() }.distinct()
        val mirroredRecord = record.copy(imageUri = normalizedUris.firstOrNull())
        val recordId = if (mirroredRecord.id == 0L) insert(mirroredRecord) else { update(mirroredRecord); mirroredRecord.id }
        deleteFields(recordId)
        if (fields.isNotEmpty()) insertFields(fields.mapIndexed { index, field -> field.copy(id = 0, recordId = recordId, sortOrder = index) })
        deleteImages(recordId)
        if (normalizedUris.isNotEmpty()) insertImages(normalizedUris.mapIndexed { index, uri -> RecordImage(recordId = recordId, imageUri = uri, sortOrder = index) })
        return mirroredRecord.copy(id = recordId)
    }
    @Transaction suspend fun deleteWithRelations(recordId: Long) {
        deleteFields(recordId)
        deleteImages(recordId)
        deleteRecordById(recordId)
    }
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY sortOrder, id") fun observeAll(): Flow<List<Folder>>
    @Query("SELECT * FROM folders ORDER BY sortOrder, id") suspend fun getAll(): List<Folder>
    @Query("SELECT * FROM folders WHERE exportId = :exportId LIMIT 1") suspend fun getByExportId(exportId: String): Folder?
    @Query("SELECT * FROM folders WHERE name = :name LIMIT 1") suspend fun getByName(name: String): Folder?
    @Insert suspend fun insert(folder: Folder): Long
    @Update suspend fun update(folder: Folder)
    @Query("DELETE FROM folders") suspend fun deleteAll()
    @Query("UPDATE records SET folderId = NULL WHERE folderId = :folderId") suspend fun moveRecordsToUncategorized(folderId: Long)
    @Query("DELETE FROM folders WHERE id = :folderId") suspend fun deleteById(folderId: Long)
    @Transaction suspend fun deleteAndUncategorize(folderId: Long) { moveRecordsToUncategorized(folderId); deleteById(folderId) }
}

@Database(entities = [Record::class, Folder::class, RecordField::class, RecordImage::class, BillRecord::class, BillCategory::class], version = 9, exportSchema = false)
abstract class RecordDatabase : RoomDatabase() {
    abstract fun recordDao(): RecordDao
    abstract fun folderDao(): FolderDao
    abstract fun billDao(): BillDao
    companion object {
        internal val MIGRATION_3_4 = object : Migration(3, 4) { override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE records ADD COLUMN folderId INTEGER"); db.execSQL("ALTER TABLE records ADD COLUMN imageUri TEXT"); db.execSQL("ALTER TABLE records ADD COLUMN isTodo INTEGER NOT NULL DEFAULT 0"); db.execSQL("ALTER TABLE records ADD COLUMN todoCompleted INTEGER NOT NULL DEFAULT 0"); db.execSQL("ALTER TABLE records ADD COLUMN backgroundColorId TEXT NOT NULL DEFAULT 'default'"); db.execSQL("ALTER TABLE records ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0"); db.execSQL("UPDATE records SET createdAt = updatedAt WHERE createdAt = 0")
            db.execSQL("CREATE TABLE IF NOT EXISTS folders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, sortOrder INTEGER NOT NULL, isSystemPreset INTEGER NOT NULL)"); db.execSQL("CREATE TABLE IF NOT EXISTS record_fields (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, recordId INTEGER NOT NULL, fieldKey TEXT NOT NULL, fieldValue TEXT NOT NULL, sensitive INTEGER NOT NULL, sortOrder INTEGER NOT NULL)"); insertDefaultFolders(db)
        } }
        internal val MIGRATION_4_5 = object : Migration(4, 5) { override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE records ADD COLUMN richTextJson TEXT") } }
        internal val MIGRATION_5_6 = object : Migration(5, 6) { override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE records ADD COLUMN exportId TEXT NOT NULL DEFAULT ''"); db.execSQL("ALTER TABLE folders ADD COLUMN exportId TEXT NOT NULL DEFAULT ''")
            db.query("SELECT id FROM records").use { cursor -> while (cursor.moveToNext()) db.execSQL("UPDATE records SET exportId = ? WHERE id = ?", arrayOf(UUID.randomUUID().toString(), cursor.getLong(0))) }
            db.query("SELECT id FROM folders").use { cursor -> while (cursor.moveToNext()) db.execSQL("UPDATE folders SET exportId = ? WHERE id = ?", arrayOf(UUID.randomUUID().toString(), cursor.getLong(0))) }
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_records_exportId ON records(exportId)"); db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_folders_exportId ON folders(exportId)")
        } }
        internal val MIGRATION_6_7 = object : Migration(6, 7) { override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE records ADD COLUMN locked INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE records ADD COLUMN passwordSalt TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN passwordVerifier TEXT")
            db.execSQL("ALTER TABLE folders ADD COLUMN locked INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE folders ADD COLUMN passwordSalt TEXT")
            db.execSQL("ALTER TABLE folders ADD COLUMN passwordVerifier TEXT")
        } }
        internal val MIGRATION_7_8 = object : Migration(7, 8) { override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS record_images (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, recordId INTEGER NOT NULL, imageUri TEXT NOT NULL, sortOrder INTEGER NOT NULL)")
            db.execSQL("INSERT INTO record_images (recordId, imageUri, sortOrder) SELECT id, imageUri, 0 FROM records WHERE imageUri IS NOT NULL AND imageUri != ''")
        } }
        internal val MIGRATION_8_9 = object : Migration(8, 9) { override fun migrate(db: SupportSQLiteDatabase) {
            createBillingTables(db)
            insertDefaultBillCategories(db)
        } }
        private fun createBillingTables(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS bill_categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, exportId TEXT NOT NULL, type TEXT NOT NULL, name TEXT NOT NULL, sortOrder INTEGER NOT NULL, isSystemPreset INTEGER NOT NULL)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bill_categories_exportId ON bill_categories(exportId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_bill_categories_type_sortOrder ON bill_categories(type, sortOrder)")
            db.execSQL("CREATE TABLE IF NOT EXISTS bill_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, exportId TEXT NOT NULL, type TEXT NOT NULL, amountMinor INTEGER NOT NULL, occurredAt INTEGER NOT NULL, categoryId INTEGER, note TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bill_records_exportId ON bill_records(exportId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_bill_records_occurredAt ON bill_records(occurredAt)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_bill_records_categoryId ON bill_records(categoryId)")
        }
        private fun insertDefaultBillCategories(db: SupportSQLiteDatabase) {
            listOf(BillType.INCOME to listOf("工资", "奖金", "兼职", "投资", "其他收入"), BillType.EXPENSE to listOf("餐饮", "交通", "购物", "居住", "娱乐", "医疗", "教育", "其他支出")).forEach { (type, names) ->
                names.forEachIndexed { index, name ->
                    db.execSQL("INSERT INTO bill_categories (exportId, type, name, sortOrder, isSystemPreset) SELECT ?, ?, ?, ?, 1 WHERE NOT EXISTS (SELECT 1 FROM bill_categories WHERE type = ? AND name = ?)", arrayOf(UUID.randomUUID().toString(), type, name, index, type, name))
                }
            }
        }
        private fun insertDefaultFolders(db: SupportSQLiteDatabase) {
            listOf("工作", "生活", "社交", "其他").forEachIndexed { index, name ->
                db.execSQL(
                    "INSERT INTO folders (exportId, name, sortOrder, isSystemPreset, locked) VALUES (?, ?, ?, 1, 0)",
                    arrayOf(UUID.randomUUID().toString(), name, index)
                )
            }
        }
        @Volatile private var instance: RecordDatabase? = null
        fun get(context: Context): RecordDatabase = instance ?: synchronized(this) { instance ?: Room.databaseBuilder(context, RecordDatabase::class.java, "records.db").addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9).addCallback(object : Callback() { override fun onCreate(db: SupportSQLiteDatabase) { insertDefaultFolders(db); createBillingTables(db); insertDefaultBillCategories(db) } }).build().also { instance = it } }
    }
}

class RecordRepository(private val database: RecordDatabase) {
    private val recordDao = database.recordDao(); private val folderDao = database.folderDao(); private val billRepository = BillRepository(database)
    val records: Flow<List<Record>> = recordDao.observeAll(); val folders: Flow<List<Folder>> = folderDao.observeAll()
    val allImages: Flow<List<RecordImage>> = recordDao.observeAllImages()
    fun record(id: Long): Flow<Record?> = recordDao.observe(id); fun fields(id: Long): Flow<List<RecordField>> = recordDao.observeFields(id)
    fun recordImages(id: Long): Flow<List<RecordImage>> = recordDao.observeImages(id)
    suspend fun save(record: Record, fields: List<RecordField>? = null, imageUris: List<String>? = null): Record {
        val document = RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)
        val effectiveImageUris = RichTextImages.merge(document, imageUris ?: if (record.id == 0L) listOfNotNull(record.imageUri) else recordDao.getImages(record.id).map { it.imageUri }.ifEmpty { listOfNotNull(record.imageUri) })
        val normalizedDocument = RichTextImages.reconcileWithAttachments(document, effectiveImageUris)
        val normalizedRecord = record.copy(
            richTextJson = RichTextJsonCodec.encode(normalizedDocument),
            imageUri = effectiveImageUris.firstOrNull(),
            note = normalizedDocument.plainText(),
            updatedAt = System.currentTimeMillis(),
            reminderEnabled = record.reminderEnabled && record.dueAt != null,
            reminderOffsetDays = record.reminderOffsetDays.takeIf { it in setOf(0, 3, 7, 30) } ?: 0
        )
        return if (fields == null && imageUris == null) {
            check(normalizedRecord.id != 0L) { "Cannot update a record before it is inserted" }
            recordDao.update(normalizedRecord)
            normalizedRecord
        } else {
            recordDao.saveWithFieldsAndImages(normalizedRecord, fields ?: recordDao.getFields(normalizedRecord.id), effectiveImageUris)
        }
    }
    suspend fun setPinned(recordId: Long, pinned: Boolean) = database.withTransaction {
        val current = recordDao.get(recordId) ?: return@withTransaction
        if (pinned) {
            val pinnedRecords = recordDao.getPinnedOldestFirst()
            val oldestPinnedId = PinnedNotesPolicy.oldestPinnedRecordId(pinnedRecords)
            if (!current.pinned && pinnedRecords.size >= MAX_PINNED_RECORDS && oldestPinnedId != null) {
                recordDao.unpin(oldestPinnedId)
            }
        }
        recordDao.update(current.copy(pinned = pinned, updatedAt = System.currentTimeMillis()))
    }
    suspend fun delete(record: Record) = recordDao.deleteWithRelations(record.id)
    suspend fun recordSnapshot(id: Long): Record? = recordDao.get(id)
    suspend fun recordsWithReminders(): List<Record> = recordDao.getAll().filter { it.reminderEnabled && !it.reminderCompleted && !it.todoCompleted }
    suspend fun addFolder(name: String, order: Int, password: String? = null): Long {
        val activePassword = password?.takeIf { it.isNotBlank() }
        val salt = activePassword?.let { AccessLock.salt() }
        val verifier = if (activePassword != null && salt != null) {
            AccessLock.verifier(activePassword.toCharArray(), salt)
        } else {
            null
        }
        return folderDao.insert(
            Folder(
                name = name.trim(),
                sortOrder = order,
                locked = activePassword != null,
                passwordSalt = salt,
                passwordVerifier = verifier
            )
        )
    }
    suspend fun renameFolder(folder: Folder, name: String) = folderDao.update(folder.copy(name = name.trim()))
    suspend fun reorderFolders(folders: List<Folder>) = database.withTransaction {
        folders.forEachIndexed { index, folder -> folderDao.update(folder.copy(sortOrder = index)) }
    }
    suspend fun updateFolder(folder: Folder) = folderDao.update(folder)
    suspend fun updateFolderLock(folderId: Long, locked: Boolean, salt: String?, verifier: String?) { folderDao.getAll().firstOrNull { it.id == folderId }?.let { folderDao.update(it.copy(locked = locked, passwordSalt = salt, passwordVerifier = verifier)) } }
    suspend fun deleteFolder(folderId: Long) = folderDao.deleteAndUncategorize(folderId)
    suspend fun snapshot(): BackupSnapshot {
        val folders = folderDao.getAll()
        val folderExportIds = folders.associate { it.id to it.exportId }
        val (categories, bills) = billRepository.snapshot()
        return BackupSnapshot(
            folders.map { BackupFolder(it.exportId, it.name, it.sortOrder, it.isSystemPreset, it.locked, it.passwordSalt, it.passwordVerifier) },
            recordDao.getAll().map { record ->
                val attachmentUris = recordDao.getImages(record.id).map { it.imageUri }.ifEmpty { listOfNotNull(record.imageUri) }
                val document = RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)
                val imageUris = RichTextImages.merge(document, attachmentUris)
                val normalizedDocument = RichTextImages.reconcileWithAttachments(document, imageUris)
                BackupRecord(record.exportId, record.folderId?.let(folderExportIds::get), record.type, record.title, record.account, record.secret, normalizedDocument.plainText(), RichTextJsonCodec.encode(normalizedDocument), record.favorite, record.updatedAt, record.pinned, record.dueAt, record.reminderEnabled, record.reminderOffsetDays, record.reminderCompleted, imageUris.firstOrNull(), record.isTodo, record.todoCompleted, record.backgroundColorId, record.createdAt, record.locked, record.passwordSalt, record.passwordVerifier, recordDao.getFields(record.id).map { BackupField(it.fieldKey, it.fieldValue, it.sensitive, it.sortOrder) }, imageUris)
            },
            categories = categories,
            bills = bills
        )
    }
    suspend fun import(snapshot: BackupSnapshot, mode: BackupImportMode): List<Record> = database.withTransaction {
        if (mode == BackupImportMode.REPLACE) { recordDao.deleteAllFields(); recordDao.deleteAllImages(); recordDao.deleteAll(); folderDao.deleteAll() }
        val folderIds = mutableMapOf<String, Long>(); snapshot.folders.forEach { incoming ->
            val current = folderDao.getByExportId(incoming.exportId)
            val id = current?.id ?: folderDao.insert(Folder(exportId = incoming.exportId, name = incoming.name, sortOrder = incoming.sortOrder, isSystemPreset = incoming.isSystemPreset, locked = incoming.locked, passwordSalt = incoming.passwordSalt, passwordVerifier = incoming.passwordVerifier))
            if (current != null) folderDao.update(current.copy(name = incoming.name, sortOrder = incoming.sortOrder, isSystemPreset = incoming.isSystemPreset, locked = incoming.locked, passwordSalt = incoming.passwordSalt, passwordVerifier = incoming.passwordVerifier))
            folderIds[incoming.exportId] = id
        }
        billRepository.import(snapshot.categories, snapshot.bills, mode)
        snapshot.records.mapNotNull { incoming ->
            val current = recordDao.getByExportId(incoming.exportId); if (mode == BackupImportMode.MERGE && current != null && current.updatedAt > incoming.updatedAt) return@mapNotNull null
            val imageUris = incoming.imageUris.map(String::trim).filter(RichTextValidator::isSafeImageUri).distinct().take(RichTextDocument.MAX_IMAGES).ifEmpty { listOfNotNull(incoming.imageUri).filter(RichTextValidator::isSafeImageUri) }
            val importedDocument = RichTextImages.reconcileWithAttachments(RichTextJsonCodec.decodeOrPlainText(incoming.richTextJson, incoming.note), imageUris)
            val record = Record(id = current?.id ?: 0, exportId = incoming.exportId, type = incoming.type, title = incoming.title, account = incoming.account, secret = incoming.secret, note = importedDocument.plainText(), richTextJson = RichTextJsonCodec.encode(importedDocument), favorite = incoming.favorite, updatedAt = incoming.updatedAt, pinned = incoming.pinned, dueAt = incoming.dueAt, reminderEnabled = incoming.reminderEnabled, reminderOffsetDays = incoming.reminderOffsetDays, reminderCompleted = incoming.reminderCompleted, folderId = incoming.folderExportId?.let(folderIds::get), imageUri = imageUris.firstOrNull(), isTodo = incoming.isTodo, todoCompleted = incoming.todoCompleted, backgroundColorId = incoming.backgroundColorId, createdAt = incoming.createdAt, locked = incoming.locked, passwordSalt = incoming.passwordSalt, passwordVerifier = incoming.passwordVerifier)
            recordDao.saveWithFieldsAndImages(record, incoming.fields.map { RecordField(recordId = 0, fieldKey = it.fieldKey, fieldValue = it.fieldValue, sensitive = it.sensitive, sortOrder = it.sortOrder) }, imageUris)
        }
    }
    suspend fun importQr(payload: AppNoteQrPayload, nowMillis: Long = System.currentTimeMillis()): Record = database.withTransaction {
        val folderId = payload.folderName?.trim()?.takeIf { it.isNotEmpty() }?.let { folderName ->
            folderDao.getByName(folderName)?.id ?: folderDao.insert(
                Folder(name = folderName, sortOrder = folderDao.getAll().size, locked = false)
            )
        }
        val record = AppNoteQrCodec.toNewRecord(payload, folderId, nowMillis)
        recordDao.saveWithFieldsAndImages(
            record,
            payload.fields.mapIndexed { index, field ->
                RecordField(recordId = 0, fieldKey = field.key, fieldValue = field.value, sensitive = field.sensitive, sortOrder = index)
            },
            emptyList()
        )
    }
}
