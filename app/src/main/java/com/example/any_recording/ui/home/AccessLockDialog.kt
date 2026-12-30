package com.example.any_recording.ui.home

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
fun AccessLockDialog(title: String, onDismiss: () -> Unit, onUnlock: (String) -> Boolean) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; error = false },
                modifier = androidx.compose.ui.Modifier.focusRequester(focusRequester),

                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                isError = error,
                supportingText = { if (error) Text("密码不正确") }
            )
        },
        confirmButton = {
            TextButton(onClick = { if (onUnlock(password)) onDismiss() else error = true }) { Text("解锁") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
