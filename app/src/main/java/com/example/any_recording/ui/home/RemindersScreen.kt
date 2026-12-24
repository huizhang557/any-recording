package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.any_recording.R
import com.example.any_recording.ui.home.formatRecordDate
import com.example.any_recording.data.Record
import java.text.DateFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    records: List<Record>,
    onComplete: (Record) -> Unit,
    onPostpone: (Record) -> Unit,
    onRenew: (Record) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reminders)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        if (records.isEmpty()) {
            Text(
                text = stringResource(R.string.empty_reminders),
                modifier = Modifier.padding(padding).padding(24.dp)
            )
        } else {
            LazyColumnWithReminders(
                records = records,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(12.dp),
                onComplete = onComplete,
                onPostpone = onPostpone,
                onRenew = onRenew
            )
        }
    }
}

@Composable
private fun LazyColumnWithReminders(
    records: List<Record>,
    modifier: Modifier,
    onComplete: (Record) -> Unit,
    onPostpone: (Record) -> Unit,
    onRenew: (Record) -> Unit
) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(records, key = { it.id }) { record ->
            val dueAt = record.dueAt
            val dueDate = dueAt?.let(::formatRecordDate)
                ?: stringResource(R.string.unknown_due_date)
            val statusResId = if (dueAt != null && dueAt < System.currentTimeMillis()) {
                R.string.reminder_overdue
            } else {
                R.string.reminder_upcoming
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.reminder_record_title))
                    Text(dueDate)
                    Text(stringResource(statusResId))
                    Button(onClick = { onComplete(record) }) {
                        Text(stringResource(R.string.mark_complete))
                    }
                    Button(onClick = { onPostpone(record) }) {
                        Text(stringResource(R.string.postpone_one_day))
                    }
                    Button(onClick = { onRenew(record) }) {
                        Text(stringResource(R.string.renew_one_year))
                    }
                }
            }
        }
    }
}
