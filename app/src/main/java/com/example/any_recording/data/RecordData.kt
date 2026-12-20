package com.example.any_recording.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

private const val LegacyAccountPassword = "账号密码"
private const val LegacyBankCard = "银行卡"
private const val LegacyPhoneCard = "手机卡"
private const val LegacySubscription = "订阅/会员"
private const val LegacyServer = "服务器"
private const val LegacyNote = "普通笔记"

enum class RecordType(val id: String) {
    ACCOUNT_PASSWORD("account_password"),
    BANK_CARD("bank_card"),
    PHONE_CARD("phone_card"),
    SUBSCRIPTION("subscription"),
    SERVER("server"),
    NOTE("note");

    companion object {
        fun fromId(id: String): RecordType = entries.firstOrNull { it.id == id } ?: NOTE

        fun fromLegacyValue(value: String): RecordType? = when (value) {
            LegacyAccountPassword -> ACCOUNT_PASSWORD
            LegacyBankCard -> BANK_CARD
            LegacyPhoneCard -> PHONE_CARD
            LegacySubscription -> SUBSCRIPTION
            LegacyServer -> SERVER
            LegacyNote -> NOTE
            else -> entries.firstOrNull { it.id == value }
        }
    }
}

@Entity(tableName = "records")
data class Record(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val account: String = "",
    val secret: String = "",
    val note: String = "",
    val favorite: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val dueAt: Long? = null,
    val reminderEnabled: Boolean = false,
    val reminderOffsetDays: Int = 7,
    val reminderCompleted: Boolean = false
)

@Dao
interface RecordDao {
    @Query("SELECT * FROM records ORDER BY pinned DESC, favorite DESC, updatedAt DESC")
    fun observeAll(): Flow<List<Record>>

    @Query("SELECT * FROM records WHERE dueAt IS NOT NULL AND reminderCompleted = 0 ORDER BY dueAt ASC")
    fun observePendingReminders(): Flow<List<Record>>

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun get(id: Long): Record?

    @Insert
    suspend fun insert(record: Record): Long

    @Update
    suspend fun update(record: Record)

    @Delete
    suspend fun delete(record: Record)
}

@Database(entities = [Record::class], version = 3, exportSchema = false)
abstract class RecordDatabase : RoomDatabase() {
    abstract fun recordDao(): RecordDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                RecordType.entries.forEach { type ->
                    val legacyLabel = when (type) {
                        RecordType.ACCOUNT_PASSWORD -> LegacyAccountPassword
                        RecordType.BANK_CARD -> LegacyBankCard
                        RecordType.PHONE_CARD -> LegacyPhoneCard
                        RecordType.SUBSCRIPTION -> LegacySubscription
                        RecordType.SERVER -> LegacyServer
                        RecordType.NOTE -> LegacyNote
                    }
                    db.execSQL(
                        "UPDATE records SET type = ? WHERE type = ?",
                        arrayOf(type.id, legacyLabel)
                    )
                }
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE records ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE records ADD COLUMN dueAt INTEGER")
                db.execSQL(
                    "ALTER TABLE records ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE records ADD COLUMN reminderOffsetDays INTEGER NOT NULL DEFAULT 7"
                )
                db.execSQL(
                    "ALTER TABLE records ADD COLUMN reminderCompleted INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile
        private var instance: RecordDatabase? = null

        fun get(context: Context): RecordDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, RecordDatabase::class.java, "records.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { instance = it }
        }
    }
}

fun parseReminderOffset(value: String): Int? = value.trim().toIntOrNull()?.takeIf { it >= 0 }

class RecordRepository(private val dao: RecordDao) {
    val records: Flow<List<Record>> = dao.observeAll()
    val pendingReminders: Flow<List<Record>> = dao.observePendingReminders()

    suspend fun save(record: Record): Record {
        val normalized = record.copy(
            reminderOffsetDays = record.reminderOffsetDays.coerceAtLeast(0),
            reminderEnabled = record.reminderEnabled && record.dueAt != null
        )
        val id = if (normalized.id == 0L) {
            dao.insert(normalized)
        } else {
            dao.update(normalized)
            normalized.id
        }
        return normalized.copy(id = id)
    }

    suspend fun delete(record: Record) = dao.delete(record)

    suspend fun get(id: Long): Record? = dao.get(id)
}
