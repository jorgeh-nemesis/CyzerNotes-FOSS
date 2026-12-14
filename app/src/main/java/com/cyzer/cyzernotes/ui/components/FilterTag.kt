package com.cyzer.cyzernotes.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzernotes.ui.theme.CyzerColors
import com.cyzer.cyzernotes.ui.theme.NoirTypography

/**
 * Rounded filter pill. Selection animates its fill, border and label colour so
 * switching filters feels fluid rather than snapping.
 */
@Composable
fun FilterTag(
    text: String,
    selected: Boolean,
    labelStyle: TextStyle = NoirTypography.labelMedium,
    onClick: () -> Unit
) {
    val container by animateColorAsState(
        targetValue = if (selected) CyzerColors.AccentSoft else CyzerColors.SurfaceElevated,
        animationSpec = tween(180),
        label = "filterContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) CyzerColors.Accent else CyzerColors.Outline,
        animationSpec = tween(180),
        label = "filterBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) CyzerColors.Accent else CyzerColors.TextSecondary,
        animationSpec = tween(180),
        label = "filterContent"
    )

    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = labelStyle.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
