package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.*
import androidx.compose.runtime.saveable.rememberSaveable
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(bills: List<BillRecord>, categories: List<BillCategory>, browserEnabled: Boolean, onSave: (BillRecord) -> Unit, onDelete: (BillRecord) -> Unit, onAddCategory: (String, String) -> Unit, onRenameCategory: (BillCategory, String) -> Unit, onDeleteCategory: (BillCategory) -> Unit, onReorder: (List<BillCategory>) -> Unit, onNotes: () -> Unit, onFavorites: () -> Unit, onTodo: () -> Unit, onSettings: () -> Unit, onBrowser: () -> Unit, onShareQr: (BillRecord, String?) -> Unit) {
    var annual by rememberSaveable { mutableStateOf(false) }; var anchor by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }; var type by rememberSaveable { mutableStateOf<String?>(null) }; var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }; var keyword by rememberSaveable { mutableStateOf("") }; var editing by remember { mutableStateOf<BillRecord?>(null) }; var manage by remember { mutableStateOf(false) }
    val date = Instant.ofEpochMilli(anchor).atZone(ZoneId.systemDefault()); val period = BillingCalculator.period(date.year, if (annual) null else date.monthValue); val filtered = BillingCalculator.filter(bills, categories, period, type, categoryId, keyword); val totals = BillingCalculator.totals(filtered); val displayedCategories = categories.filter { type == null || it.type == type }
    Scaffold(topBar = { TopAppBar(title = { Text("账单") }, actions = { IconButton(onClick = { manage = true }) { Icon(Icons.Default.Category, "管理分类") } }) }, bottomBar = { AppNavigationBar(AppSection.Billing, onNotes, onFavorites, onTodo, {}, browserEnabled, onBrowser) }, floatingActionButton = { FloatingActionButton(onClick = { editing = BillRecord(type = BillType.EXPENSE, amountMinor = 0, occurredAt = System.currentTimeMillis()) }) { Icon(Icons.Default.Add, "新增账单") } }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SummaryCard(period, totals, annual, { annual = !annual }, { anchor = if (annual) date.minusYears(1).toInstant().toEpochMilli() else date.minusMonths(1).toInstant().toEpochMilli() }, { anchor = if (annual) date.plusYears(1).toInstant().toEpochMilli() else date.plusMonths(1).toInstant().toEpochMilli() }) }
            item { OutlinedTextField(value = keyword, onValueChange = { value -> keyword = value }, modifier = Modifier.fillMaxWidth(), label = { Text("搜索分类或备注") }, leadingIcon = { Icon(Icons.Default.Search, "搜索") }, singleLine = true) }
            item { FilterRow(type, categoryId, displayedCategories, { type = it; categoryId = null }, { categoryId = it }) }
            if (filtered.isEmpty()) item { Text("当前周期没有符合条件的账单", Modifier.fillMaxWidth().padding(32.dp), style = MaterialTheme.typography.bodyLarge) }
            items(filtered, key = { it.id }) { bill -> val category = categories.firstOrNull { it.id == bill.categoryId }; BillCard(bill, category?.name, { editing = bill }, { onShareQr(bill, category?.name) }) }
        }
    }
    editing?.let { bill -> BillEditorDialog(bill, categories.filter { it.type == bill.type }, { editing = null }, { onSave(it); editing = null }, { if (bill.id != 0L) onDelete(bill); editing = null }) }
    if (manage) CategoryManagerDialog(categories, { manage = false }, onAddCategory, onRenameCategory, onDeleteCategory, onReorder)
}

@Composable private fun SummaryCard(period: BillPeriod, totals: BillTotals, annual: Boolean, onMode: () -> Unit, previous: () -> Unit, next: () -> Unit) = Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { IconButton(previous) { Icon(Icons.Default.ChevronLeft, "上一周期") }; Text(period.label, style = MaterialTheme.typography.titleLarge); IconButton(next) { Icon(Icons.Default.ChevronRight, "下一周期") } }; TextButton(onMode) { Text(if (annual) "切换到月度" else "切换到年度") }; Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("收入 ${BillingCalculator.formatAmount(totals.incomeMinor)}", color = Color(0xFF16803C)); Text("支出 ${BillingCalculator.formatAmount(totals.expenseMinor)}", color = MaterialTheme.colorScheme.error) }; Text("净额 ${BillingCalculator.formatAmount(totals.netMinor)}", style = MaterialTheme.typography.titleMedium) } }
@Composable private fun FilterRow(type: String?, categoryId: Long?, categories: List<BillCategory>, onType: (String?) -> Unit, onCategory: (Long?) -> Unit) { var expanded by remember { mutableStateOf(false) }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(type == null, { onType(null) }, { Text("全部") }); FilterChip(type == BillType.INCOME, { onType(BillType.INCOME) }, { Text("收入") }); FilterChip(type == BillType.EXPENSE, { onType(BillType.EXPENSE) }, { Text("支出") }); Box { AssistChip({ expanded = true }, { Text(categories.firstOrNull { it.id == categoryId }?.name ?: "分类") }); DropdownMenu(expanded, { expanded = false }) { DropdownMenuItem({ Text("全部分类") }, { onCategory(null); expanded = false }); categories.forEach { category -> DropdownMenuItem({ Text(category.name) }, { onCategory(category.id); expanded = false }) } } } } }
@Composable private fun BillCard(bill: BillRecord, categoryName: String?, onEdit: () -> Unit, onQr: () -> Unit) = Card(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text(categoryName ?: "未分类", style = MaterialTheme.typography.titleMedium); Text("${if (bill.type == BillType.INCOME) "收入" else "支出"} · ${BillingCalculator.dayLabel(bill.occurredAt)}"); if (bill.note.isNotBlank()) Text(bill.note, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Column(horizontalAlignment = androidx.compose.ui.Alignment.End) { Text((if (bill.type == BillType.INCOME) "+" else "-") + BillingCalculator.formatAmount(bill.amountMinor), color = if (bill.type == BillType.INCOME) Color(0xFF16803C) else MaterialTheme.colorScheme.error); IconButton(onQr) { Icon(Icons.Default.QrCode, "导出账单二维码") } } } }
@Composable private fun BillEditorDialog(initial: BillRecord, categories: List<BillCategory>, onDismiss: () -> Unit, onSave: (BillRecord) -> Unit, onDelete: () -> Unit) { var type by remember(initial.id) { mutableStateOf(initial.type) }; var amount by remember(initial.id) { mutableStateOf(if (initial.amountMinor == 0L) "" else BigDecimal.valueOf(initial.amountMinor, 2).toPlainString()) }; var date by remember(initial.id) { mutableStateOf(BillingCalculator.dayLabel(initial.occurredAt)) }; var categoryId by remember(initial.id) { mutableStateOf(initial.categoryId) }; var note by remember(initial.id) { mutableStateOf(initial.note) }; var error by remember { mutableStateOf<String?>(null) }; val options = categories.filter { it.type == type }; AlertDialog(onDismiss, title = { Text(if (initial.id == 0L) "新增账单" else "编辑账单") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Row { FilterChip(type == BillType.INCOME, { type = BillType.INCOME; categoryId = null }, { Text("收入") }); Spacer(Modifier.width(8.dp)); FilterChip(type == BillType.EXPENSE, { type = BillType.EXPENSE; categoryId = null }, { Text("支出") }) }; OutlinedTextField(amount, { amount = it }, label = { Text("金额") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true); OutlinedTextField(date, { date = it }, label = { Text("日期（yyyy-MM-dd）") }, singleLine = true); var open by remember { mutableStateOf(false) }; Box { OutlinedButton({ open = true }) { Text(options.firstOrNull { it.id == categoryId }?.name ?: "选择分类（可选）") }; DropdownMenu(open, { open = false }) { DropdownMenuItem({ Text("未分类") }, { categoryId = null; open = false }); options.forEach { c -> DropdownMenuItem({ Text(c.name) }, { categoryId = c.id; open = false }) } } }; OutlinedTextField(note, { note = it }, label = { Text("备注") }); error?.let { Text(it, color = MaterialTheme.colorScheme.error) } } }, confirmButton = { TextButton(onClick = { val parsed = BillingCalculator.parseAmountMinor(amount); val millis = runCatching { java.time.LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull(); if (parsed == null || millis == null) error = "请填写有效的大于 0 的金额和日期" else onSave(initial.copy(type = type, amountMinor = parsed, occurredAt = millis, categoryId = categoryId, note = note)) }) { Text("保存") } }, dismissButton = { Row { if (initial.id != 0L) TextButton(onDelete) { Text("删除") }; TextButton(onDismiss) { Text("取消") } } }) }
@Composable
private fun CategoryManagerDialog(
    categories: List<BillCategory>,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
    onRename: (BillCategory, String) -> Unit,
    onDelete: (BillCategory) -> Unit,
    onReorder: (List<BillCategory>) -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(BillType.EXPENSE) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BillCategory?>(null) }
    var deleting by remember { mutableStateOf<BillCategory?>(null) }
    val shown = categories.filter { it.type == type }.sortedBy { it.sortOrder }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分类管理") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(type == BillType.INCOME, { type = BillType.INCOME }, { Text("收入") })
                        FilterChip(type == BillType.EXPENSE, { type = BillType.EXPENSE }, { Text("支出") })
                    }
                    IconButton(onClick = { adding = true }) { Icon(Icons.Default.Add, "新增分类") }
                }
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp, max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(shown, key = { it.id }) { category ->
                        val index = shown.indexOf(category)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(category.name, Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = { editing = category }) { Icon(Icons.Default.Edit, "重命名分类") }
                            IconButton(onClick = { if (index > 0) onReorder(shown.toMutableList().apply { add(index - 1, removeAt(index)) }) }, enabled = index > 0) { Icon(Icons.Default.ArrowUpward, "上移分类") }
                            IconButton(onClick = { if (index < shown.lastIndex) onReorder(shown.toMutableList().apply { add(index + 1, removeAt(index)) }) }, enabled = index < shown.lastIndex) { Icon(Icons.Default.ArrowDownward, "下移分类") }
                            IconButton(onClick = { deleting = category }) { Icon(Icons.Default.Delete, "删除分类") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } },
    )
    if (adding) CategoryNameDialog("新增分类", null, categories, type, { adding = false }, { name -> onAdd(type, name); adding = false })
    editing?.let { category -> CategoryNameDialog("重命名分类", category, categories, category.type, { editing = null }, { name -> onRename(category, name); editing = null }) }
    deleting?.let { category ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("删除分类？") }, text = { Text("删除后，该分类下的账单会变为未分类。") }, confirmButton = { TextButton(onClick = { onDelete(category); deleting = null }) { Text("删除") } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } })
    }
}

@Composable
private fun CategoryNameDialog(title: String, category: BillCategory?, categories: List<BillCategory>, type: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember(category?.id) { mutableStateOf(category?.name.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Column { OutlinedTextField(name, { name = it; error = null }, label = { Text("分类名称") }, singleLine = true, isError = error != null); error?.let { Text(it, color = MaterialTheme.colorScheme.error) } } }, confirmButton = { TextButton(onClick = { val normalized = name.trim(); when { normalized.isEmpty() -> error = "分类名称不能为空"; categories.any { it.type == type && it.name.trim().equals(normalized, true) && it.id != category?.id } -> error = "分类名称已存在"; else -> onConfirm(normalized) } }) { Text("保存") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}
