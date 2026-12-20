package com.example.any_recording.ui.type

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Label
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.any_recording.R
import com.example.any_recording.data.RecordType

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TypeScreen(onSelect: (RecordType) -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.choose_type)) }) }) { paddingValues ->
        LazyColumn(contentPadding = paddingValues) {
            items(RecordType.entries, key = { it.id }) { type ->
                ListItem(
                    headlineContent = { Text(stringResource(type.labelResId)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(type) },
                    leadingContent = { Icon(Icons.Default.Label, contentDescription = null) },
                    trailingContent = {
                        Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.new_record_of_type, stringResource(type.labelResId)))
                    },
                    supportingContent = { Text(stringResource(R.string.new_record_of_type, stringResource(type.labelResId))) },
                    tonalElevation = androidx.compose.ui.unit.Dp.Hairline
                )
            }
        }
    }
}
