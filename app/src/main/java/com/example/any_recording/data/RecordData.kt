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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "records")
data class Record(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = "note",
    val title: String = "",
    val account: String = "",
    val secret: String = "",
    val note: String = "",
    val favorite: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val dueAt: Long? = null,
    val reminderEnabled: Boolean = false,
    val reminderOffsetDays: Int = 0,
    val reminderCompleted: Boolean = false,
    val folderId: Long? = null,
    val imageUri: String? = null,
    val isTodo: Boolean = false,
    val todoCompleted: Boolean = false,
    val backgroundColorId: String = BackgroundColorId.DEFAULT,
    val createdAt: Long = System.currentTimeMillis()
)

object BackgroundColorId {
    const val DEFAULT = "default"
    const val PRIMARY = "primary"
    const val SECONDARY = "secondary"
    const val TERTIARY = "tertiary"
    const val PURPLE = "purple"
    const val GREEN = "green"
    const val YELLOW = "yellow"
    const val BLUE = "blue"

    /** Presets for newly edited records; legacy semantic values remain readable. */
    val presetEntries = listOf(PURPLE, GREEN, YELLOW, BLUE)
    val entries = listOf(DEFAULT, PRIMARY, SECONDARY, TERTIARY) + presetEntries
}

@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val isSystemPreset: Boolean = false
)

@Entity(tableName = "record_fields")
data class RecordField(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordId: Long,
    val fieldKey: String,
    val fieldValue: String,
    val sensitive: Boolean = false,
    val sortOrder: Int = 0
)

@Dao
interface RecordDao {
    @Query("SELECT * FROM records ORDER BY pinned DESC, favorite DESC, updatedAt DESC")
    fun observeAll(): Flow<List<Record>>

    @Query("SELECT * FROM records WHERE id = :id")
    fun observe(id: Long): Flow<Record?>

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun get(id: Long): Record?

    @Insert
    suspend fun insert(record: Record): Long

    @Update
    suspend fun update(record: Record)

    @Delete
    suspend fun delete(record: Record)

    @Query("DELETE FROM record_fields WHERE recordId = :recordId")
    suspend fun deleteFields(recordId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFields(fields: List<RecordField>)

    @Query("SELECT * FROM record_fields WHERE recordId = :recordId ORDER BY sortOrder, id")
    fun observeFields(recordId: Long): Flow<List<RecordField>>

    @Transaction
    suspend fun saveWithFields(record: Record, fields: List<RecordField>): Record {
        val recordId = if (record.id == 0L) insert(record) else {
            update(record)
            record.id
        }
        deleteFields(recordId)
        if (fields.isNotEmpty()) {
            insertFields(fields.mapIndexed { index, field ->
                field.copy(id = 0, recordId = recordId, sortOrder = index)
            })
        }
        return record.copy(id = recordId)
    }
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<Folder>>

    @Insert
    suspend fun insert(folder: Folder): Long

    @Update
    suspend fun update(folder: Folder)

    @Query("UPDATE records SET folderId = NULL WHERE folderId = :folderId")
    suspend fun moveRecordsToUncategorized(folderId: Long)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteById(folderId: Long)

    @Transaction
    suspend fun deleteAndUncategorize(folderId: Long) {
        moveRecordsToUncategorized(folderId)
        deleteById(folderId)
    }
}

@Database(entities = [Record::class, Folder::class, RecordField::class], version = 4, exportSchema = false)
abstract class RecordDatabase : RoomDatabase() {
    abstract fun recordDao(): RecordDao
    abstract fun folderDao(): FolderDao

    companion object {
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE records ADD COLUMN folderId INTEGER")
                db.execSQL("ALTER TABLE records ADD COLUMN imageUri TEXT")
                db.execSQL("ALTER TABLE records ADD COLUMN isTodo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE records ADD COLUMN todoCompleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE records ADD COLUMN backgroundColorId TEXT NOT NULL DEFAULT 'default'")
                db.execSQL("ALTER TABLE records ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE records SET createdAt = updatedAt WHERE createdAt = 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS folders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, sortOrder INTEGER NOT NULL, isSystemPreset INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS record_fields (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, recordId INTEGER NOT NULL, fieldKey TEXT NOT NULL, fieldValue TEXT NOT NULL, sensitive INTEGER NOT NULL, sortOrder INTEGER NOT NULL)")
                insertDefaultFolders(db)
            }
        }

        private fun insertDefaultFolders(db: SupportSQLiteDatabase) {
            listOf("工作", "生活", "社交", "其他").forEachIndexed { index, name ->
                db.execSQL("INSERT INTO folders (name, sortOrder, isSystemPreset) VALUES (?, ?, 1)", arrayOf(name, index))
            }
        }

        @Volatile private var instance: RecordDatabase? = null

        fun get(context: Context): RecordDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, RecordDatabase::class.java, "records.db")
                .addMigrations(MIGRATION_3_4)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) = insertDefaultFolders(db)
                })
                .build()
                .also { instance = it }
        }
    }
}

class RecordRepository(
    private val recordDao: RecordDao,
    private val folderDao: FolderDao
) {
    val records: Flow<List<Record>> = recordDao.observeAll()
    val folders: Flow<List<Folder>> = folderDao.observeAll()

    fun record(id: Long): Flow<Record?> = recordDao.observe(id)
    fun fields(id: Long): Flow<List<RecordField>> = recordDao.observeFields(id)

    suspend fun save(record: Record, fields: List<RecordField>): Record = recordDao.saveWithFields(
        record.copy(
            reminderEnabled = record.reminderEnabled && record.dueAt != null,
            reminderOffsetDays = record.reminderOffsetDays.takeIf { it in setOf(0, 3, 7, 30) } ?: 0
        ),
        fields
    )

    suspend fun delete(record: Record) = recordDao.delete(record)
    suspend fun addFolder(name: String, order: Int) = folderDao.insert(Folder(name = name.trim(), sortOrder = order))
    suspend fun renameFolder(folder: Folder, name: String) = folderDao.update(folder.copy(name = name.trim()))
    suspend fun deleteFolder(folderId: Long) = folderDao.deleteAndUncategorize(folderId)
}
