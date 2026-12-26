package com.cyzer.cyzernotes.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * True only where the full glass treatment can be rendered properly: Android 12+ has
 * RenderEffect blur, so dialogs/sheets get a real blurred backdrop and the
 * translucent sheen. Older devices get the original flat solid surfaces instead of a
 * half-glass imitation.
 */
@Composable
fun rememberGlassEnabled(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Tracks how many glass dialogs/sheets are currently open so the activity root can
 * blur its own content behind them. This blurs inside our window with RenderEffect,
 * which works even on OEMs that ignore cross-window blur, and is a no-op when no
 * glass overlay is present.
 */
@Stable
class GlassBackdropController {
    var activeCount by mutableIntStateOf(0)
        private set

    fun acquire() {
        activeCount++
    }

    fun release() {
        activeCount = (activeCount - 1).coerceAtLeast(0)
    }
}

val LocalGlassBackdropController = staticCompositionLocalOf { GlassBackdropController() }

/**
 * Cyzer glass, distilled from cyzer-brand.css: a translucent dark fill, a 155-degree
 * white-to-black sheen and a hairline border with a faint top highlight.
 * Drawn in a single cached pass with no animated shaders. On Android 12+ overlays draw
 * over the blurred activity content (see [GlassWindowBackdrop]); on older devices this
 * falls back to the original flat solid surface.
 */
@Composable
fun Modifier.cyzerGlass(
    shape: Shape,
    base: Color = CyzerColors.GlassCardFill,
    borderWidth: Float = 1f,
): Modifier {
    if (!rememberGlassEnabled()) {
        return this.clip(shape).background(CyzerColors.SurfaceElevated)
    }
    return this
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val border = borderWidth.dp.toPx()
            val sheen =
                Brush.linearGradient(
                    colors = listOf(Color(0x16FFFFFF), Color(0x04FFFFFF), Color(0x2E000000)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            val line =
                Brush.linearGradient(
                    colors = listOf(Color(0x66FFFFFF), Color(0x1FFFFFFF), Color(0x12FFFFFF)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            val borderPath = Path().apply { addOutline(outline) }
            onDrawBehind {
                drawOutline(outline, base)
                drawOutline(outline, sheen)
                drawPath(borderPath, line, style = Stroke(width = border))
                drawLine(
                    color = CyzerColors.GlassHighlight,
                    start = Offset(border * 2f, border),
                    end = Offset(size.width - border * 2f, border),
                    strokeWidth = border,
                )
            }
        }
}

/** Rounded-top sheet shape shared by the modal sheets. */
val CyzerSheetShape: Shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

/** Static ambient backdrop: obsidian canvas with two faint signal-green blooms. */
fun Modifier.cyzerAmbientBackground(): Modifier =
    drawWithCache {
        val topGlow =
            Brush.radialGradient(
                colors = listOf(CyzerColors.AmbientGlow, Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.02f),
                radius = size.width * 1.05f,
            )
        val bottomGlow =
            Brush.radialGradient(
                colors = listOf(CyzerColors.AmbientGlowSoft, Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.98f),
                radius = size.width * 0.8f,
            )
        onDrawBehind {
            drawRect(CyzerColors.Background)
            drawRect(topGlow)
            drawRect(bottomGlow)
        }
    }

/**
 * Lock-screen backdrop: the obsidian canvas with two soft signal blooms placed behind
 * the unlock card. Static gradients only; the blooms exist so the Haze blur on the
 * card has a visible, Apple-like frosted edge to diffuse.
 */
fun Modifier.cyzerLockAmbientBackground(): Modifier =
    drawWithCache {
        val topGlow =
            Brush.radialGradient(
                colors = listOf(CyzerColors.AmbientGlow, Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.02f),
                radius = size.width * 1.05f,
            )
        val bottomGlow =
            Brush.radialGradient(
                colors = listOf(CyzerColors.AmbientGlowSoft, Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.98f),
                radius = size.width * 0.8f,
            )
        val leftBloom =
            Brush.radialGradient(
                colorStops = arrayOf(
                    0f to CyzerColors.LockBloomPrimary,
                    0.45f to CyzerColors.LockBloomPrimarySoft,
                    1f to Color.Transparent,
                ),
                center = Offset(size.width * 0.16f, size.height * 0.32f),
                radius = size.width * 0.62f,
            )
        val rightBloom =
            Brush.radialGradient(
                colorStops = arrayOf(
                    0f to CyzerColors.LockBloomSecondary,
                    0.5f to CyzerColors.LockBloomSecondarySoft,
                    1f to Color.Transparent,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.70f),
                radius = size.width * 0.58f,
            )
        onDrawBehind {
            drawRect(CyzerColors.Background)
            drawRect(topGlow)
            drawRect(bottomGlow)
            drawRect(leftBloom)
            drawRect(rightBloom)
        }
    }

/** Blur radius applied to the backdrop behind glass overlays; mirrors the brand range. */
val GlassWindowBlurRadius = 28.dp

/**
 * Must be called from inside a dialog/sheet that uses the glass treatment. On Android
 * 12+ it asks the activity root to blur its content behind this window, which gives a
 * real backdrop blur that OEM window managers cannot strip. No-op on devices that get
 * the flat fallback.
 */
@Composable
fun GlassWindowBackdrop() {
    if (!rememberGlassEnabled()) return
    val controller = LocalGlassBackdropController.current
    DisposableEffect(controller) {
        controller.acquire()
        onDispose { controller.release() }
    }
}

/** Glass fill for dialogs when real backdrop blur is live; flat solid otherwise. */
@Composable
fun rememberGlassCardFill(): Color =
    if (rememberGlassEnabled()) CyzerColors.GlassCardFillBlurred else CyzerColors.SurfaceElevated

/** Glass fill for bottom sheets when real backdrop blur is live; flat solid otherwise. */
@Composable
fun rememberGlassSheetFill(): Color =
    if (rememberGlassEnabled()) CyzerColors.GlassSheetFillBlurred else CyzerColors.SurfaceElevated

/**
 * Overflow menu rendered with the same glass surface as the dialogs. The popup is its
 * own window, so [GlassWindowBackdrop] blurs the activity content behind it while it
 * is open; devices without full glass support get a flat solid menu.
 */
@Composable
fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val fill = rememberGlassCardFill()
    val glass = rememberGlassEnabled()
    if (expanded && glass) GlassWindowBackdrop()
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.cyzerGlass(shape, fill),
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = if (glass) 10.dp else 4.dp,
        content = content
    )
}

/**
 * Drop-in glass replacement for Material's AlertDialog. Keeps every existing call site
 * unchanged, applies the glass surface on Android 12+ (flat solid below) and
 * blurs the activity content behind the dialog while it is open.
 */
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    @Suppress("UNUSED_PARAMETER") containerColor: Color = Color.Unspecified,
    iconContentColor: Color = Color.Unspecified,
    titleContentColor: Color = Color.Unspecified,
    textContentColor: Color = Color.Unspecified,
    tonalElevation: Dp = 0.dp,
    properties: DialogProperties = DialogProperties()
) {
    val dialogShape = RoundedCornerShape(24.dp)
    val fill = rememberGlassCardFill()
    GlassWindowBackdrop()
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.cyzerGlass(dialogShape, fill),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = dialogShape,
        containerColor = Color.Transparent,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = 0.dp,
        properties = properties
    )
}
