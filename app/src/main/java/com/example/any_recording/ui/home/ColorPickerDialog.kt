package com.example.any_recording.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.any_recording.ui.theme.isValidCustomBackgroundColor

internal val colorPickerPresets = listOf("#FFFFFBFE", "#FFF5F5F5", "#FFFFF8E7", "#FFFFC0CB", "#FFB3D9FF", "#FFB8E0D2", "#FFD7E8FF")

fun committedCustomColor(input: String): String? = input.trim().uppercase().takeIf(::isValidCustomBackgroundColor)

@Composable
fun ColorPickerDialog(initialColor: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var fieldValue by remember(initialColor) { mutableStateOf(TextFieldValue(initialColor, TextRange(initialColor.length))) }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    val value = fieldValue.text
    val valid = committedCustomColor(value)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择颜色") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colorPickerPresets.forEach { preset ->
                        IconButton(onClick = { fieldValue = TextFieldValue(preset, TextRange(preset.length)) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Palette, "选择预设颜色", tint = Color(android.graphics.Color.parseColor(preset)))
                        }
                    }
                }
                OutlinedTextField(value = fieldValue, onValueChange = { fieldValue = it }, modifier = Modifier.fillMaxWidth().focusRequester(focusRequester), label = { Text("HEX 色值") }, singleLine = true, isError = value.isNotBlank() && valid == null)
                valid?.let { color -> Text("预览", color = Color(android.graphics.Color.parseColor(color)), modifier = Modifier.background(Color(android.graphics.Color.parseColor(color)), CircleShape).padding(8.dp)) }
            }
        },
        confirmButton = { Button(onClick = { valid?.let(onConfirm) }, enabled = valid != null) { Text("确定") } },
        dismissButton = { Button(onClick = onDismiss) { Text("取消") } },
    )
}
