package com.example.any_recording.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

object BillType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
    val entries = setOf(INCOME, EXPENSE)
}

@Entity(
    tableName = "bill_categories",
    indices = [Index(value = ["exportId"], unique = true), Index(value = ["type", "sortOrder"])]
)
data class BillCategory(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exportId: String = UUID.randomUUID().toString(),
    val type: String,
    val name: String,
    val sortOrder: Int = 0,
    val isSystemPreset: Boolean = false
)

@Entity(
    tableName = "bill_records",
    indices = [Index(value = ["exportId"], unique = true), Index(value = ["occurredAt"]), Index(value = ["categoryId"])]
)
data class BillRecord(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exportId: String = UUID.randomUUID().toString(),
    val type: String,
    val amountMinor: Long,
    val occurredAt: Long,
    val categoryId: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface BillDao {
    @Query("SELECT * FROM bill_records ORDER BY occurredAt DESC, id DESC") fun observeBills(): Flow<List<BillRecord>>
    @Query("SELECT * FROM bill_categories ORDER BY type, sortOrder, id") fun observeCategories(): Flow<List<BillCategory>>
    @Query("SELECT * FROM bill_records") suspend fun getAllBills(): List<BillRecord>
    @Query("SELECT * FROM bill_categories ORDER BY type, sortOrder, id") suspend fun getAllCategories(): List<BillCategory>
    @Query("SELECT * FROM bill_records WHERE exportId = :exportId LIMIT 1") suspend fun billByExportId(exportId: String): BillRecord?
    @Query("SELECT * FROM bill_categories WHERE exportId = :exportId LIMIT 1") suspend fun categoryByExportId(exportId: String): BillCategory?
    @Query("SELECT * FROM bill_categories WHERE type = :type AND name = :name LIMIT 1") suspend fun categoryByTypeAndName(type: String, name: String): BillCategory?
    @Insert suspend fun insertBill(bill: BillRecord): Long
    @Update suspend fun updateBill(bill: BillRecord)
    @Delete suspend fun deleteBill(bill: BillRecord)
    @Insert suspend fun insertCategory(category: BillCategory): Long
    @Update suspend fun updateCategory(category: BillCategory)
    @Query("UPDATE bill_records SET categoryId = NULL WHERE categoryId = :categoryId") suspend fun uncategorize(categoryId: Long)
    @Query("DELETE FROM bill_categories WHERE id = :categoryId") suspend fun deleteCategoryById(categoryId: Long)
    @Query("DELETE FROM bill_records") suspend fun deleteAllBills()
    @Query("DELETE FROM bill_categories") suspend fun deleteAllCategories()
    @Transaction suspend fun deleteCategory(categoryId: Long) { uncategorize(categoryId); deleteCategoryById(categoryId) }
}

data class BillPeriod(val startInclusive: Long, val endExclusive: Long, val label: String)
data class BillTotals(val incomeMinor: Long, val expenseMinor: Long) { val netMinor: Long get() = incomeMinor - expenseMinor }

data class BillPeriodCursor(val year: Int, val month: Int?, val annual: Boolean)
data class ImportSummary(
    val importedCount: Int,
    val reusedCategoryCount: Int,
    val createdCategoryCount: Int,
    val incomeMinor: Long,
    val expenseMinor: Long
) {
    val netMinor: Long get() = incomeMinor - expenseMinor
}


sealed interface BillCategoryFilter {
    data object All : BillCategoryFilter
    data object Uncategorized : BillCategoryFilter
    data class Specific(val categoryId: Long) : BillCategoryFilter
}

object BillingCalculator {
    fun parseAmountMinor(text: String): Long? = runCatching {
        val value = text.trim().replace(",", "").toBigDecimal()
        if (value <= BigDecimal.ZERO) null else value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }.getOrNull()
    fun formatAmount(minor: Long): String = NumberFormat.getCurrencyInstance(java.util.Locale.CHINA).format(BigDecimal.valueOf(minor, 2))
    fun period(year: Int, month: Int?, zoneId: ZoneId = ZoneId.systemDefault()): BillPeriod {
        val start = if (month == null) ZonedDateTime.of(year, 1, 1, 0, 0, 0, 0, zoneId) else ZonedDateTime.of(year, month, 1, 0, 0, 0, 0, zoneId)
        val end = if (month == null) start.plusYears(1) else start.plusMonths(1)
        return BillPeriod(start.toInstant().toEpochMilli(), end.toInstant().toEpochMilli(), if (month == null) "${year}年" else "${year}年${month}月")
    }
    fun totals(bills: List<BillRecord>): BillTotals = BillTotals(bills.filter { it.type == BillType.INCOME }.sumOf { it.amountMinor }, bills.filter { it.type == BillType.EXPENSE }.sumOf { it.amountMinor })
    fun filter(
        bills: List<BillRecord>,
        categories: List<BillCategory>,
        period: BillPeriod,
        type: String?,
        categoryFilter: BillCategoryFilter,
        keyword: String
    ): List<BillRecord> {
        val names = categories.associate { it.id to it.name }
        val normalized = keyword.trim()
        return bills.filter { bill ->
            bill.occurredAt in period.startInclusive until period.endExclusive &&
                (type == null || bill.type == type) &&
                when (categoryFilter) {
                    BillCategoryFilter.All -> true
                    BillCategoryFilter.Uncategorized -> bill.categoryId == null
                    is BillCategoryFilter.Specific -> bill.categoryId == categoryFilter.categoryId
                } &&
                (normalized.isEmpty() || bill.note.contains(normalized, true) || names[bill.categoryId].orEmpty().contains(normalized, true))
        }.sortedWith(compareByDescending<BillRecord> { it.occurredAt }.thenByDescending { it.id })
    }
    fun dayLabel(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().toString()

    /** Keeps period navigation at or before the system current month/year. */
    fun canMoveForward(cursor: BillPeriodCursor, now: java.time.LocalDate = java.time.LocalDate.now()): Boolean =
        if (cursor.annual) cursor.year < now.year else cursor.year < now.year || (cursor.year == now.year && cursor.month.orEmpty() < now.monthValue)
}

private fun Int?.orEmpty(): Int = this ?: 1

class BillRepository(private val database: RecordDatabase) {
    private val dao = database.billDao()
    val bills: Flow<List<BillRecord>> = dao.observeBills()
    val categories: Flow<List<BillCategory>> = dao.observeCategories()
    suspend fun saveBill(bill: BillRecord): BillRecord {
        require(bill.type in BillType.entries) { "账单类型无效" }; require(bill.amountMinor > 0) { "金额必须大于 0" }
        val normalized = bill.copy(note = bill.note.trim(), updatedAt = System.currentTimeMillis())
        return if (normalized.id == 0L) normalized.copy(id = dao.insertBill(normalized)) else { dao.updateBill(normalized); normalized }
    }
    suspend fun deleteBill(bill: BillRecord) = dao.deleteBill(bill)
    suspend fun addCategory(type: String, name: String, sortOrder: Int): Long { require(type in BillType.entries); val normalized = name.trim(); require(normalized.isNotEmpty()) { "分类名称不能为空" }; require(dao.categoryByTypeAndName(type, normalized) == null) { "该分类已存在" }; return dao.insertCategory(BillCategory(type = type, name = normalized, sortOrder = sortOrder)) }
    suspend fun renameCategory(category: BillCategory, name: String) { val normalized = name.trim(); require(normalized.isNotEmpty()) { "分类名称不能为空" }; val duplicate = dao.categoryByTypeAndName(category.type, normalized); require(duplicate == null || duplicate.id == category.id) { "该分类已存在" }; dao.updateCategory(category.copy(name = normalized)) }
    suspend fun deleteCategory(category: BillCategory) = database.withTransaction { dao.deleteCategory(category.id) }
    suspend fun reorder(categories: List<BillCategory>) = database.withTransaction { categories.forEachIndexed { index, category -> dao.updateCategory(category.copy(sortOrder = index)) } }
    suspend fun snapshot(): Pair<List<BackupBillCategory>, List<BackupBillRecord>> {
        val categories = dao.getAllCategories(); val exports = categories.associate { it.id to it.exportId }
        return categories.map { BackupBillCategory(it.exportId, it.type, it.name, it.sortOrder, it.isSystemPreset) } to dao.getAllBills().map { BackupBillRecord(it.exportId, it.type, it.amountMinor, it.occurredAt, it.categoryId?.let(exports::get), it.note, it.createdAt, it.updatedAt) }
    }
    suspend fun import(categories: List<BackupBillCategory>, bills: List<BackupBillRecord>, mode: BackupImportMode) = database.withTransaction {
        if (mode == BackupImportMode.REPLACE) { dao.deleteAllBills(); dao.deleteAllCategories() }
        val ids = mutableMapOf<String, Long>()
        categories.forEach { incoming ->
            require(incoming.type in BillType.entries && incoming.name.isNotBlank()) { "备份账单分类无效" }
            val current = dao.categoryByExportId(incoming.exportId)
            val id = current?.id ?: dao.insertCategory(BillCategory(exportId = incoming.exportId, type = incoming.type, name = incoming.name, sortOrder = incoming.sortOrder, isSystemPreset = incoming.isSystemPreset))
            if (current != null) dao.updateCategory(current.copy(type = incoming.type, name = incoming.name, sortOrder = incoming.sortOrder, isSystemPreset = incoming.isSystemPreset))
            ids[incoming.exportId] = id
        }
        bills.forEach { incoming ->
            require(incoming.type in BillType.entries && incoming.amountMinor > 0) { "备份账单无效" }
            val current = dao.billByExportId(incoming.exportId)
            if (mode == BackupImportMode.MERGE && current != null && current.updatedAt > incoming.updatedAt) return@forEach
            val bill = BillRecord(current?.id ?: 0, incoming.exportId, incoming.type, incoming.amountMinor, incoming.occurredAt, incoming.categoryExportId?.let(ids::get), incoming.note, incoming.createdAt, incoming.updatedAt)
            if (current == null) dao.insertBill(bill) else dao.updateBill(bill)
        }
    }
    suspend fun importQr(payload: AppBillQrPayload): ImportSummary = database.withTransaction {
        val name = payload.categoryName?.trim()?.takeIf { it.isNotEmpty() }
        var reused = 0
        var created = 0
        val categoryId = name?.let { categoryName ->
            dao.categoryByTypeAndName(payload.type, categoryName)?.let { reused++; it.id }
                ?: run {
                    created++
                    dao.insertCategory(BillCategory(type = payload.type, name = categoryName, sortOrder = dao.getAllCategories().count { it.type == payload.type }))
                }
        }
        dao.insertBill(BillRecord(type = payload.type, amountMinor = payload.amountMinor, occurredAt = payload.occurredAt, categoryId = categoryId, note = payload.note, createdAt = payload.createdAt, updatedAt = System.currentTimeMillis()))
        ImportSummary(1, reused, created, if (payload.type == BillType.INCOME) payload.amountMinor else 0, if (payload.type == BillType.EXPENSE) payload.amountMinor else 0)
    }
    suspend fun importBundle(payload: BillBundleQrPayload): ImportSummary = database.withTransaction {
        var reused = 0
        var created = 0
        var income = 0L
        var expense = 0L
        payload.bills.forEach { incoming ->
            val categoryId = incoming.categoryName?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
                dao.categoryByTypeAndName(incoming.type, name)?.let { reused++; it.id }
                    ?: run {
                        created++
                        dao.insertCategory(BillCategory(type = incoming.type, name = name, sortOrder = dao.getAllCategories().count { it.type == incoming.type }))
                    }
            }
            dao.insertBill(BillRecord(type = incoming.type, amountMinor = incoming.amountMinor, occurredAt = incoming.occurredAt, categoryId = categoryId, note = incoming.note, createdAt = incoming.createdAt, updatedAt = System.currentTimeMillis()))
            if (incoming.type == BillType.INCOME) income += incoming.amountMinor else expense += incoming.amountMinor
        }
        ImportSummary(payload.bills.size, reused, created, income, expense)
    }
}
