package com.cyzer.cyzernotes.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Cyzer Notes' "obsidian" variant of the suite palette.
 *
 * Same API and accent as Cyzer Pass / Cyzer Gen ([CyzerColors.Accent] is
 * identical), but the neutral ramp sits ~8 points darker so notes breathe on a
 * rich near-black canvas without falling back to harsh pure black.
 *
 * Keep hex literals here and nowhere else — screens reference these tokens.
 */
object CyzerColors {
    val Background       = Color(0xFF0A0A0C) // deep obsidian canvas
    val Surface          = Color(0xFF121215) // editor canvas, sheets
    val SurfaceElevated  = Color(0xFF19191D) // note cards, settings groups, badges
    val SurfaceHighlight = Color(0xFF222227) // pressed states, active chips
    val Outline          = Color(0xFF2B2B31) // subtle 1dp card borders
    val OutlineStrong    = Color(0xFF5A5A64) // form-control boundaries (non-text contrast)

    // Cyzer brand palette (Identidade Visual v3): Signal is the accent,
    // Growth is the slightly deeper companion.
    val Accent           = Color(0xFF00CF6A)
    val AccentSoft       = Color(0x1F00CF6A) // radial glow, selected card wash
    val AccentBorder     = Color(0x5000CF6A)
    val AccentTrack      = Color(0x3000CF6A)
    val Growth           = Color(0xFF06B051)

    val TextPrimary      = Color(0xFFF5F5F7) // soft white, avoids OLED halation
    val TextSecondary    = Color(0xFFB4B4BE)
    val TextMuted        = Color(0xFF8E8E98)

    val Warning          = Color(0xFFFFC857)
    val WarningSoft      = Color(0x1AFFC857)
    val Danger           = Color(0xFFFF6B6B)

    // Dark glass tokens shared with Pass / Gen, tuned for the obsidian canvas.
    // Blurred variants are used when real backdrop blur is live (Android 12+);
    // older devices get flat solid surfaces instead.
    val GlassCardFill          = Color(0xD00D0D10)
    val GlassBarFill           = Color(0xC80D0D10)
    val GlassCardSelected      = Color(0xCF121E18)
    val GlassSheetFill         = Color(0xD80C0C0F)
    val GlassCardFillBlurred   = Color(0x990A0A0D)
    val GlassSheetFillBlurred  = Color(0xA809090B)
    val GlassHighlight         = Color(0x33FFFFFF)
    // Secondary translucent layers for controls nested inside a glass surface.
    val GlassLayerFill         = Color(0x12FFFFFF)
    val GlassLayerBorder       = Color(0x1FFFFFFF)
    val AmbientGlow            = Color(0x1A00CF6A)
    val AmbientGlowSoft        = Color(0x0F00CF6A)
    // Lock-screen blooms: slightly denser than the ambient glows so the Haze blur on
    // the unlock card has a visible frosted edge to diffuse.
    val LockBloomPrimary       = Color(0x3800CF6A)
    val LockBloomPrimarySoft   = Color(0x1A00CF6A)
    val LockBloomSecondary     = Color(0x2E06B051)
    val LockBloomSecondarySoft = Color(0x1406B051)
}

/** Shared shape language: soft, rounded M3 surfaces (Pass/Gen parity). */
val CyzerNotesShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

private val ObsidianColorScheme = darkColorScheme(
    primary            = CyzerColors.Accent,
    onPrimary          = Color.Black,
    primaryContainer   = CyzerColors.SurfaceHighlight,
    onPrimaryContainer = CyzerColors.TextPrimary,
    secondary          = CyzerColors.Growth,
    onSecondary        = Color.Black,
    background         = CyzerColors.Background,
    onBackground       = CyzerColors.TextPrimary,
    surface            = CyzerColors.Surface,
    onSurface          = CyzerColors.TextPrimary,
    surfaceVariant     = CyzerColors.SurfaceHighlight,
    onSurfaceVariant   = CyzerColors.TextSecondary,
    outline            = CyzerColors.Outline,
    outlineVariant     = CyzerColors.SurfaceHighlight,
    tertiary           = CyzerColors.Warning,
    onTertiary         = Color.Black,
    error              = CyzerColors.Danger,
    onError            = Color.Black
)

private val MaterialDefaults = Typography()

/**
 * Cyzer identity v3.0: Inter carries headings and body copy; JetBrains Mono
 * is reserved for the wordmark, counters, credential-like metadata and code
 * so the app keeps its "noir" character without feeling like a terminal.
 * Every Material style is mapped so no component falls back to Roboto.
 */
val NoirTypography = Typography(
    displayLarge = MaterialDefaults.displayLarge.copy(fontFamily = InterFontFamily),
    displayMedium = MaterialDefaults.displayMedium.copy(fontFamily = InterFontFamily),
    displaySmall = MaterialDefaults.displaySmall.copy(fontFamily = InterFontFamily),
    headlineLarge = MaterialDefaults.headlineLarge.copy(fontFamily = InterFontFamily),
    headlineMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
        color = CyzerColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        color = CyzerColors.TextPrimary
    ),
    titleLarge = MaterialDefaults.titleLarge.copy(fontFamily = InterFontFamily),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        color = CyzerColors.TextPrimary
    ),
    titleSmall = MaterialDefaults.titleSmall.copy(fontFamily = InterFontFamily),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = CyzerColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = CyzerColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = CyzerColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
        color = CyzerColors.TextSecondary
    )
)

@Composable
fun CyzerNotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ObsidianColorScheme,
        typography = NoirTypography,
        shapes = CyzerNotesShapes
    ) {
        Surface(color = Color.Transparent, contentColor = CyzerColors.TextPrimary) {
            content()
        }
    }
}

// ── Legacy aliases ───────────────────────────────────────────────────────────
// Screens still importing the old flat tokens resolve to the new palette so the
// migration can proceed screen by screen without breaking the build.

val BlackCanvas: Color get() = CyzerColors.Background
val GraphiteContainer: Color get() = CyzerColors.SurfaceElevated
val DialogBorder: Color get() = CyzerColors.Outline
val SettingsCardFill: Color get() = CyzerColors.SurfaceElevated
val StructuralDivider: Color get() = CyzerColors.Outline
val CardBorderAccent: Color get() = CyzerColors.Outline
val AccentGreen: Color get() = CyzerColors.Accent

val TextPrimary: Color get() = CyzerColors.TextPrimary
val TextDescription: Color get() = CyzerColors.TextMuted
val SecureRed: Color get() = CyzerColors.Danger

val PriorityHighFill: Color get() = CyzerColors.Danger
val PriorityMediumFill: Color get() = CyzerColors.Warning
val PriorityLowFill: Color get() = CyzerColors.Accent
