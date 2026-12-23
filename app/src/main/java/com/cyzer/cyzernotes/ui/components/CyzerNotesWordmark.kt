package com.cyzer.cyzernotes.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.cyzer.cyzernotes.ui.theme.CyzerColors
import com.cyzer.cyzernotes.ui.theme.JetBrainsMonoFontFamily

/**
 * Two-tone "CyzerNotes" wordmark — "Cyzer" in soft white and "Notes" in the
 * suite accent, matching the Cyzer Pass / Cyzer Gen lock screens.
 */
@Composable
fun CyzerNotesWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 26.sp
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Cyzer",
            color = CyzerColors.TextPrimary,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = (-0.5).sp
        )
        Text(
            text = "Notes",
            color = CyzerColors.Accent,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = (-0.5).sp
        )
    }
}
