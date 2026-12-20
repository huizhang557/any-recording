package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.any_recording.R
import com.example.any_recording.data.DueFilter
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordSort
import com.example.any_recording.data.RecordType
import com.example.any_recording.ui.type.labelResId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(records: List<Record>, filter: RecordFilter, onFilterChange: (RecordFilter) -> Unit, onAdd: () -> Unit, onReminders: () -> Unit, onEdit: (Record) -> Unit, onDelete: (Record) -> Unit, onToggleFavorite: (Record) -> Unit, onTogglePinned: (Record) -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.home_title)) }, actions = {
        IconButton(onClick = onReminders) { Icon(Icons.Default.Notifications, stringResource(R.string.reminders)) }
        IconButton(onClick = onAdd) { Icon(Icons.Default.Add, stringResource(R.string.add_record)) }
    }) }) { paddingValues ->
        Column(Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 12.dp)) {
            OutlinedTextField(value = filter.query, onValueChange = { onFilterChange(filter.copy(query = it)) }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.search)) }, singleLine = true)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterControls(filter, onFilterChange) }
                if (records.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(24.dp)) { Text(stringResource(R.string.empty_records)) } }
                items(records, key = { it.id }) { record -> RecordCard(record, onEdit, onDelete, onToggleFavorite, onTogglePinned) }
            }
        }
    }
}

@Composable private fun FilterControls(filter: RecordFilter, onChange: (RecordFilter) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(filter.favoritesOnly, { onChange(filter.copy(favoritesOnly = !filter.favoritesOnly)) }, { Text(stringResource(R.string.favorites_only)) })
            FilterChip(filter.pinnedOnly, { onChange(filter.copy(pinnedOnly = !filter.pinnedOnly)) }, { Text(stringResource(R.string.pinned_only)) })
            FilterChip(filter.dueFilter == DueFilter.OVERDUE, { onChange(filter.copy(dueFilter = if (filter.dueFilter == DueFilter.OVERDUE) DueFilter.ALL else DueFilter.OVERDUE)) }, { Text(stringResource(R.string.overdue)) })
            FilterChip(filter.dueFilter == DueFilter.WITHIN_SEVEN_DAYS, { onChange(filter.copy(dueFilter = if (filter.dueFilter == DueFilter.WITHIN_SEVEN_DAYS) DueFilter.ALL else DueFilter.WITHIN_SEVEN_DAYS)) }, { Text(stringResource(R.string.within_seven_days)) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RecordType.entries.forEach { type -> FilterChip(filter.type == type, { onChange(filter.copy(type = if (filter.type == type) null else type)) }, { Text(stringResource(type.labelResId)) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RecordSort.entries.forEach { sort -> FilterChip(filter.sort == sort, { onChange(filter.copy(sort = sort)) }, { Text(stringResource(when (sort) { RecordSort.UPDATED -> R.string.sort_updated; RecordSort.DUE -> R.string.sort_due; RecordSort.TITLE -> R.string.sort_title })) }) }
        }
    }
}

@Composable private fun RecordCard(record: Record, onEdit: (Record) -> Unit, onDelete: (Record) -> Unit, onToggleFavorite: (Record) -> Unit, onTogglePinned: (Record) -> Unit) {
    val type = RecordType.fromId(record.type)
    Card(onClick = { onEdit(record) }, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp)) {
        Column(Modifier.weight(1f)) { Text(record.title.ifBlank { stringResource(type.labelResId) }, style = MaterialTheme.typography.titleMedium); Text(stringResource(type.labelResId), color = MaterialTheme.colorScheme.primary) }
        Row { IconButton(onClick = { onTogglePinned(record) }) { Icon(Icons.Default.PushPin, stringResource(if (record.pinned) R.string.unpin else R.string.pin)) }; IconButton(onClick = { onToggleFavorite(record) }) { Icon(if (record.favorite) Icons.Default.Star else Icons.Default.StarBorder, stringResource(if (record.favorite) R.string.unfavorite else R.string.favorite)) }; IconButton(onClick = { onDelete(record) }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) } }
    } }
}
