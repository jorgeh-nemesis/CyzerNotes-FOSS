package com.cyzer.cyzernotes.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cyzer.cyzernotes.ui.theme.AccentGreen
import com.cyzer.cyzernotes.util.LocalStrings

/**
 * Language toggle rendered with the shared outlined Material icon set so it
 * matches the rest of the toolbar iconography. Keeps a 48dp touch target.
 */
@Composable
fun GlobeIcon(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = AccentGreen
) {
    val s = LocalStrings.current
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(role = Role.Button, onClickLabel = s.toggleLanguage) { onClick() }
            .semantics { contentDescription = s.toggleLanguage },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Language,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(size)
        )
    }
}
