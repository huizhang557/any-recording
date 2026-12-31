package com.example.any_recording.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.*
import com.example.any_recording.ui.common.AppIconButton
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(
    bills: List<BillRecord>,
    categories: List<BillCategory>,
    browserEnabled: Boolean,
    onSave: (BillRecord, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onDelete: (BillRecord) -> Unit,
    onAddCategory: (String, String) -> Unit,
    onRenameCategory: (BillCategory, String) -> Unit,
    onDeleteCategory: (BillCategory) -> Unit,
    onReorder: (List<BillCategory>) -> Unit,
    onNotes: () -> Unit,
    onFavorites: () -> Unit,
    onTodo: () -> Unit,
    onBilling: () -> Unit,
    onSettings: () -> Unit,
    onBrowser: () -> Unit,
    onScanQr: () -> Unit,
    onShareQr: (BillRecord, String?) -> Unit,
    onShareBundleQr: (BillBundleQrPayload) -> Unit
) {
    var annual by rememberSaveable { mutableStateOf(false) }; var anchor by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }; var type by rememberSaveable { mutableStateOf<String?>(null) }; var categoryFilter by remember { mutableStateOf<BillCategoryFilter>(BillCategoryFilter.All) }; var keyword by rememberSaveable { mutableStateOf("") }; var editing by remember { mutableStateOf<BillRecord?>(null) }; var pendingDelete by remember { mutableStateOf<BillRecord?>(null) }; var manage by remember { mutableStateOf(false) }
    val date = Instant.ofEpochMilli(anchor).atZone(ZoneId.systemDefault()); val period = BillingCalculator.period(date.year, if (annual) null else date.monthValue); val displayed = BillingCalculator.filter(bills, categories, period, type, categoryFilter, keyword); val totals = BillingCalculator.totals(displayed); val options = categories.filter { type == null || it.type == type }.sortedBy { it.sortOrder }
    val canNext = BillingCalculator.canMoveForward(BillPeriodCursor(date.year, if (annual) null else date.monthValue, annual), LocalDate.now())
    Scaffold(
        topBar = { TopAppBar({ Text("账单") }, actions = { AppIconButton(onScanQr) { Icon(Icons.Default.QrCodeScanner, "扫描账单二维码") }; AppIconButton({ manage = true }) { Icon(Icons.Default.Category, "管理分类") } }) },
        bottomBar = {
            AppNavigationBar(
                selected = AppSection.Billing,
                onNotes = onNotes,
                onFavorites = onFavorites,
                onTodo = onTodo,
                onBilling = onBilling,
                browserEnabled = browserEnabled,
                onBrowser = onBrowser
            )
        },
        floatingActionButton = { FloatingActionButton({ editing = BillRecord(type = BillType.EXPENSE, amountMinor = 0, occurredAt = System.currentTimeMillis()) }) { Icon(Icons.Default.Add, "新增账单") } }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SummaryCard(period, totals, annual, canNext, { annual = !annual }, { anchor = if (annual) date.minusYears(1).toInstant().toEpochMilli() else date.minusMonths(1).toInstant().toEpochMilli() }, { anchor = if (annual) date.plusYears(1).toInstant().toEpochMilli() else date.plusMonths(1).toInstant().toEpochMilli() }, { onShareBundleQr(BillBundleQrPayload(annual, date.year, if (annual) null else date.monthValue, displayed.map { bill -> BillBundleItem(bill.type, bill.amountMinor, bill.occurredAt, categories.firstOrNull { it.id == bill.categoryId }?.name, bill.note, bill.createdAt) })) }) }
            item { OutlinedTextField(keyword, { keyword = it }, Modifier.fillMaxWidth(), label = { Text("搜索分类或备注") }, leadingIcon = { Icon(Icons.Default.Search, "搜索") }, singleLine = true) }
            item { BillCategoryHorizontalSelector(type, categoryFilter, options, { selectedType -> type = selectedType }, { selectedFilter -> categoryFilter = selectedFilter }) }

            if (displayed.isEmpty()) item { Text("当前周期没有符合条件的账单", Modifier.fillMaxWidth().padding(32.dp)) }
            items(displayed, key = { it.id }) { bill -> BillCard(bill, categories.firstOrNull { it.id == bill.categoryId }?.name, { editing = bill }, { onShareQr(bill, categories.firstOrNull { it.id == bill.categoryId }?.name) }) }
        }
    }
    editing?.let { bill ->
        BillEditorDialog(
            initial = bill,
            allCategories = categories,
            onDismiss = { editing = null },
            onSave = { updatedBill, onSuccess, onError -> onSave(updatedBill, onSuccess, onError) },
            onDelete = { pendingDelete = bill }
        )
    }
    pendingDelete?.let { bill ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除账单？") },
            text = { Text("确定删除这条${if (bill.type == BillType.INCOME) "收入" else "支出"}账单吗？删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(bill)
                    pendingDelete = null
                    editing = null
                }) { Text("确认删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }
    if (manage) CategoryManagerDialog(categories, { manage = false }, onAddCategory, onRenameCategory, onDeleteCategory, onReorder)
}

@Composable private fun SummaryCard(period: BillPeriod, totals: BillTotals, annual: Boolean, canNext: Boolean, onMode: () -> Unit, previous: () -> Unit, next: () -> Unit, onBundle: () -> Unit) = Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { AppIconButton(previous) { Icon(Icons.Default.ChevronLeft, "上一周期") }; Text(period.label, style = MaterialTheme.typography.titleLarge); AppIconButton(next, enabled = canNext) { Icon(Icons.Default.ChevronRight, "下一周期") } }; Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onMode) { Text(if (annual) "切换到月度" else "切换到年度") }; TextButton(onBundle) { Text("导出集合二维码") } }; Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("收入 ${BillingCalculator.formatAmount(totals.incomeMinor)}", color = Color(0xFF16803C)); Text("支出 ${BillingCalculator.formatAmount(totals.expenseMinor)}", color = MaterialTheme.colorScheme.error) }; Text("净额 ${BillingCalculator.formatAmount(totals.netMinor)}", style = MaterialTheme.typography.titleMedium) } }

@Composable
fun BillCategoryHorizontalSelector(type: String?, filter: BillCategoryFilter, categories: List<BillCategory>, onType: (String?) -> Unit, onFilter: (BillCategoryFilter) -> Unit) {
    val state = rememberScrollState()
    val selectedIndex = when (filter) {
        BillCategoryFilter.All -> 0
        BillCategoryFilter.Uncategorized -> 1
        is BillCategoryFilter.Specific -> categories.indexOfFirst { it.id == filter.categoryId } + 2
    }
    LaunchedEffect(type, filter, categories.size) { state.animateScrollTo(selectedIndex.coerceAtLeast(0) * 72) }
    Row(Modifier.fillMaxWidth().horizontalScroll(state), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(filter == BillCategoryFilter.All && type == null, { onType(null); onFilter(BillCategoryFilter.All) }, { Text("全部") })
        FilterChip(filter == BillCategoryFilter.Uncategorized && type == null, { onType(null); onFilter(BillCategoryFilter.Uncategorized) }, { Text("未分类") })
        FilterChip(type == BillType.INCOME && filter == BillCategoryFilter.All, { onType(BillType.INCOME); onFilter(BillCategoryFilter.All) }, { Text("收入") })
        FilterChip(type == BillType.EXPENSE && filter == BillCategoryFilter.All, { onType(BillType.EXPENSE); onFilter(BillCategoryFilter.All) }, { Text("支出") })
        categories.forEach { category ->
            FilterChip(filter == BillCategoryFilter.Specific(category.id), { onType(category.type); onFilter(BillCategoryFilter.Specific(category.id)) }, { Text(category.name) })
        }
    }
}

@Composable
private fun BillCategoryHorizontalSelector(type: String?, categoryId: Long?, categories: List<BillCategory>, onType: (String?) -> Unit, onCategory: (Long?) -> Unit) {
    val filter = categoryId?.let(BillCategoryFilter::Specific) ?: BillCategoryFilter.All
    BillCategoryHorizontalSelector(type, filter, categories, onType) { selected ->
        onCategory((selected as? BillCategoryFilter.Specific)?.categoryId)
    }
}

@Composable private fun BillCard(bill: BillRecord, categoryName: String?, onEdit: () -> Unit, onQr: () -> Unit) = Card(onClick = onEdit, Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text(categoryName ?: "未分类", style = MaterialTheme.typography.titleMedium); Text("${if (bill.type == BillType.INCOME) "收入" else "支出"} · ${BillingCalculator.dayLabel(bill.occurredAt)}"); if (bill.note.isNotBlank()) Text(bill.note, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Column(horizontalAlignment = Alignment.End) { Text((if (bill.type == BillType.INCOME) "+" else "-") + BillingCalculator.formatAmount(bill.amountMinor), color = if (bill.type == BillType.INCOME) Color(0xFF16803C) else MaterialTheme.colorScheme.error); AppIconButton(onQr) { Icon(Icons.Default.QrCode, "导出账单二维码") } } } }

@Composable private fun BillEditorDialog(initial: BillRecord, allCategories: List<BillCategory>, onDismiss: () -> Unit, onSave: (BillRecord, () -> Unit, (String) -> Unit) -> Unit, onDelete: () -> Unit) {
    var type by remember(initial.id) { mutableStateOf(initial.type) }
    val amountFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(initial.id) {
        if (initial.id == 0L) {
            amountFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }
 var amount by remember(initial.id) { mutableStateOf(if (initial.amountMinor == 0L) "" else BigDecimal.valueOf(initial.amountMinor, 2).toPlainString()) }; var date by remember(initial.id) { mutableStateOf(BillingCalculator.dayLabel(initial.occurredAt)) }; var categoryId by remember(initial.id) { mutableStateOf(initial.categoryId) }; var note by remember(initial.id) { mutableStateOf(initial.note) }; var error by remember { mutableStateOf<String?>(null) }; var saving by remember(initial.id) { mutableStateOf(false) }; val options = allCategories.filter { it.type == type }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (initial.id == 0L) "新增账单" else "编辑账单") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(type == BillType.INCOME, { if (!saving) { type = BillType.INCOME; categoryId = null } }, { Text("收入") }); FilterChip(type == BillType.EXPENSE, { if (!saving) { type = BillType.EXPENSE; categoryId = null } }, { Text("支出") }) }; OutlinedTextField(amount, { if (!saving) amount = it }, modifier = Modifier.focusRequester(amountFocusRequester), label = { Text("金额") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, enabled = !saving); OutlinedTextField(date, { if (!saving) date = it }, label = { Text("日期（yyyy-MM-dd）") }, singleLine = true, enabled = !saving); BillCategoryHorizontalSelector(type, categoryId, options, { selectedType: String? -> if (!saving) { type = selectedType ?: type; categoryId = null } }, { selectedCategoryId: Long? -> if (!saving) categoryId = selectedCategoryId }); OutlinedTextField(note, { if (!saving) note = it }, label = { Text("备注") }, enabled = !saving); error?.let { Text(it, color = MaterialTheme.colorScheme.error) } } },
        confirmButton = { TextButton(enabled = !saving, onClick = { val parsed = BillingCalculator.parseAmountMinor(amount); val millis = runCatching { LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull(); if (parsed == null || millis == null) error = "请填写有效的大于 0 的金额和日期" else { error = null; saving = true; onSave(initial.copy(type = type, amountMinor = parsed, occurredAt = millis, categoryId = categoryId, note = note), { saving = false; onDismiss() }, { message -> saving = false; error = message }) } }) { Text(if (saving) "保存中…" else "保存") } },
        dismissButton = { Row { if (initial.id != 0L) TextButton(enabled = !saving, onClick = onDelete) { Text("删除") }; TextButton(enabled = !saving, onClick = onDismiss) { Text("取消") } } }
    )
}

@Composable private fun CategoryManagerDialog(categories: List<BillCategory>, onDismiss: () -> Unit, onAdd: (String, String) -> Unit, onRename: (BillCategory, String) -> Unit, onDelete: (BillCategory) -> Unit, onReorder: (List<BillCategory>) -> Unit) { var type by rememberSaveable { mutableStateOf(BillType.EXPENSE) }; var adding by remember { mutableStateOf(false) }; var editing by remember { mutableStateOf<BillCategory?>(null) }; val shown = categories.filter { it.type == type }.sortedBy { it.sortOrder }; AlertDialog(onDismissRequest = onDismiss, title = { Text("分类管理") }, text = { Column { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(type == BillType.INCOME, { type = BillType.INCOME }, { Text("收入") }); FilterChip(type == BillType.EXPENSE, { type = BillType.EXPENSE }, { Text("支出") }) }; FilledTonalIconButton(onClick = { adding = true }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Add, contentDescription = "新增分类") } }; shown.forEach { category -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(category.name, Modifier.weight(1f)); AppIconButton({ editing = category }) { Icon(Icons.Default.Edit, "重命名分类") }; AppIconButton({ onDelete(category) }) { Icon(Icons.Default.Delete, "删除分类") } } } } }, confirmButton = { TextButton(onDismiss) { Text("完成") } }); if (adding) CategoryNameDialog("新增分类", null, categories, type, { adding = false }) { onAdd(type, it); adding = false }; editing?.let { category -> CategoryNameDialog("重命名分类", category, categories, category.type, { editing = null }) { onRename(category, it); editing = null } } }
@Composable private fun CategoryNameDialog(title: String, category: BillCategory?, categories: List<BillCategory>, type: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) { var name by remember(category?.id) { mutableStateOf(category?.name.orEmpty()) }; var error by remember { mutableStateOf<String?>(null) }; val focusRequester = remember(category?.id) { FocusRequester() }; val keyboardController = LocalSoftwareKeyboardController.current; var fieldValue by remember(category?.id) { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }; LaunchedEffect(category?.id) { focusRequester.requestFocus(); keyboardController?.show() }; AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Column { OutlinedTextField(value = fieldValue, onValueChange = { fieldValue = it; name = it.text }, modifier = Modifier.focusRequester(focusRequester), label = { Text("分类名称") }, singleLine = true); error?.let { Text(it, color = MaterialTheme.colorScheme.error) } } }, confirmButton = { TextButton({ val value = name.trim(); when { value.isEmpty() -> error = "分类名称不能为空"; categories.any { it.type == type && it.name.equals(value, true) && it.id != category?.id } -> error = "分类名称已存在"; else -> onConfirm(value) } }) { Text("保存") } }, dismissButton = { TextButton(onDismiss) { Text("取消") } })}
