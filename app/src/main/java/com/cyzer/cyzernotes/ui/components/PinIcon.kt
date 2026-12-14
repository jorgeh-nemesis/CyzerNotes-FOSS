package com.cyzer.cyzernotes.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cyzer.cyzernotes.ui.theme.AccentGreen
import com.cyzer.cyzernotes.ui.theme.TextPrimary
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin as FilledPushPin
import androidx.compose.material.icons.outlined.PushPin as OutlinedPushPin

/**
 * Shared pushpin icon: outlined when unpinned, filled and accented when pinned.
 * Callers supply the contentDescription via semantics on [modifier].
 */
@Composable
fun PinIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    pinnedColor: Color = AccentGreen,
    unpinnedColor: Color = TextPrimary,
    pinned: Boolean = false
) {
    Icon(
        imageVector = if (pinned) Icons.Filled.FilledPushPin else Icons.Outlined.OutlinedPushPin,
        contentDescription = null,
        tint = if (pinned) pinnedColor else unpinnedColor,
        modifier = modifier.size(size)
    )
}
