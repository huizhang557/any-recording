package com.example.any_recording.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.any_recording.ui.designsystem.AppDimensions

/** Project-standard icon-only action with a 48 dp minimum touch target and 24 dp icon slot. */
@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .sizeIn(minWidth = AppDimensions.iconButtonTouchTarget, minHeight = AppDimensions.iconButtonTouchTarget)
            .semantics {
                role = Role.Button
                contentDescription?.let { this.contentDescription = it }
            },
    ) {
        Box(Modifier.size(AppDimensions.iconSlot), contentAlignment = Alignment.Center) { content() }
    }
}

/** Compact icon action for dense image-card controls, with a 40 dp touch target and 20 dp icon slot. */
@Composable
fun AppCompactIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = AppDimensions.compactIconButtonTouchTarget, minHeight = AppDimensions.compactIconButtonTouchTarget)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription?.let { this.contentDescription = it }
            },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { content() } }
}
