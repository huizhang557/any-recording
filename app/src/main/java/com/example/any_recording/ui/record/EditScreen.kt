package com.example.any_recording.ui.record

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.any_recording.R
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordType
import com.example.any_recording.data.parseReminderOffset
import com.example.any_recording.ui.type.labelResId
import java.text.DateFormat
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    initial: Record,
    onSave: (Record) -> Unit,
    onBack: () -> Unit
) {
    var record by remember { mutableStateOf(initial) }
    var showSecret by remember { mutableStateOf(false) }
    var offsetsExpanded by remember { mutableStateOf(false) }
    var offsetText by remember { mutableStateOf(initial.reminderOffsetDays.toString()) }
    val context = LocalContext.current
    val type = RecordType.fromId(record.type)
    val parsedOffset = parseReminderOffset(offsetText)

    val datePicker = {
        val calendar = Calendar.getInstance().apply {
            record.dueAt?.let(::setTimeInMillis)
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val selected = Calendar.getInstance().apply {
                    set(year, month, day, 9, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                record = record.copy(dueAt = selected, reminderCompleted = false)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (initial.id == 0L) R.string.add_record else R.string.edit_record
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            parsedOffset?.let { onSave(record.copy(reminderOffsetDays = it)) }
                        },
                        enabled = parsedOffset != null
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(type.labelResId))
            OutlinedTextField(
                value = record.title,
                onValueChange = { record = record.copy(title = it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.title)) }
            )
            if (type != RecordType.NOTE) {
                OutlinedTextField(
                    value = record.account,
                    onValueChange = { record = record.copy(account = it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.account_or_address)) }
                )
            }
            OutlinedTextField(
                value = record.secret,
                onValueChange = { record = record.copy(secret = it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.sensitive_information)) },
                visualTransformation = if (showSecret) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    TextButton(onClick = { showSecret = !showSecret }) {
                        Text(
                            stringResource(
                                if (showSecret) R.string.hide_secret else R.string.show_secret
                            )
                        )
                    }
                }
            )
            OutlinedTextField(
                value = record.note,
                onValueChange = { record = record.copy(note = it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.note)) }
            )
            TextButton(onClick = datePicker) {
                Text(stringResource(R.string.select_due_date))
            }
            record.dueAt?.let { dueAt ->
                Text(DateFormat.getDateInstance().format(dueAt))
                TextButton(onClick = {
                    record = record.copy(dueAt = null, reminderEnabled = false)
                }) {
                    Text(stringResource(R.string.clear_due_date))
                }
            }
            RowCheck(
                label = stringResource(R.string.enable_reminder),
                checked = record.reminderEnabled && record.dueAt != null,
                onChecked = { checked -> record = record.copy(reminderEnabled = checked) }
            )
            if (record.dueAt != null) {
                ExposedDropdownMenuBox(
                    expanded = offsetsExpanded,
                    onExpandedChange = { offsetsExpanded = it }
                ) {
                    OutlinedTextField(
                        value = offsetText,
                        onValueChange = { offsetText = it },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        label = { Text(stringResource(R.string.reminder_offset)) },
                        supportingText = {
                            Text(stringResource(R.string.reminder_offset_help))
                        },
                        isError = offsetText.isNotEmpty() && parsedOffset == null,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(offsetsExpanded)
                        }
                    )
                    DropdownMenu(
                        expanded = offsetsExpanded,
                        onDismissRequest = { offsetsExpanded = false }
                    ) {
                        listOf(7, 3, 0).forEach { days ->
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(R.string.reminder_offset_days, days))
                                },
                                onClick = {
                                    offsetText = days.toString()
                                    offsetsExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowCheck(
    label: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    Row {
        Checkbox(checked = checked, onCheckedChange = onChecked)
        Text(label, modifier = Modifier.padding(top = 12.dp))
    }
}
