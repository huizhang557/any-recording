package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.any_recording.R
import com.example.any_recording.data.Record
import java.text.DateFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(records: List<Record>, onComplete: (Record) -> Unit, onPostpone: (Record) -> Unit, onRenew: (Record) -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.reminders)) }) }) { padding ->
        if (records.isEmpty()) {
            Text(stringResource(R.string.empty_reminders), Modifier.padding(padding).padding(24.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(records, key = { it.id }) { record ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(record.title.ifBlank { stringResource(R.string.reminder_notification_default_title) })
                            Text(DateFormat.getDateInstance().format(record.dueAt))
                            Button(onClick = { onComplete(record) }) { Text(stringResource(R.string.mark_complete)) }
                            Button(onClick = { onPostpone(record) }) { Text(stringResource(R.string.postpone_one_day)) }
                            Button(onClick = { onRenew(record) }) { Text(stringResource(R.string.renew_one_year)) }
                        }
                    }
                }
            }
        }
    }
}
