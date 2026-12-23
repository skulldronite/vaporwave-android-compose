package com.vui.vaporwave.ui.components

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** A dropdown menu entry with a leading icon that closes its menu ([onDismiss]) before running [onClick]. */
@Composable
internal fun AppMenuItem(
    label: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = {
            onDismiss()
            onClick()
        },
    )
}
