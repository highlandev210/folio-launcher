@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package dev.personalspace.launcher.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.personalspace.launcher.R
import dev.personalspace.launcher.data.AppThemeStyle

/** Colours for each theme style + light/dark mode. */
@Immutable
data class Palette(
    val paper: Color,
    val ink: Color,
    val muted: Color,
    val hairline: Color,
    val faint: Color,
    val placeholder: Color,
    val track: Color,
    val barFill: Color,
    val greyDot: Color,
    val scrim: Color,
    val surfaceCard: Color = paper,
    val surfaceStrong: Color = paper,
    val accent: Color = ink,
    val onAccent: Color = paper,
    val accentContainer: Color = paper,
    val onAccentContainer: Color = ink,
    val danger: Color = Color(0xFFFF2056),
)

val InterTight = FontFamily(
    Font(R.font.inter_tight_200, FontWeight(200)),
    Font(R.font.inter_tight_250, FontWeight(250)),
    Font(R.font.inter_tight_300, FontWeight(300)),
    Font(R.font.inter_tight_400, FontWeight(400)),
)

/** Shape, typography, surface and interaction tokens that separate theme styles. */
@Immutable
data class DesignTokens(
    val style: AppThemeStyle = AppThemeStyle.Editorial,
    val fontFamily: FontFamily = InterTight,
    val useRipple: Boolean = false,
    val useTonalCards: Boolean = false,
    val showBorderOnButtons: Boolean = true,
    val expressiveWeights: Boolean = false,
    val buttonShape: Shape = RectangleShape,
    val cardShape: Shape = RectangleShape,
    val inputShape: Shape = RectangleShape,
    val sheetShape: Shape = RectangleShape,
    val cellShape: Shape = RectangleShape,
    val barShape: Shape = RectangleShape,
    val showSheetHandle: Boolean = false,
) {
    val isExpressive: Boolean get() = style == AppThemeStyle.Expressive
    val isWarm: Boolean get() = style == AppThemeStyle.Warm
}

/** Light Editorial: exactly the Tidy file's colours. */
val LightPalette = Palette(
    paper = Color(0xFFFAFAFA),
    ink = Color(0xFF111111),
    muted = Color(0xFF6B6B6B),
    hairline = Color(0x1A000000),
    faint = Color(0x4D111111),
    placeholder = Color(0x80111111),
    track = Color(0x0F000000),
    barFill = Color(0x66111111),
    greyDot = Color(0x666B6B6B),
    scrim = Color(0x52000000),
)

/** Dark Editorial: mirrored paper and ink, muted at 5.1:1 contrast. */
val DarkPalette = Palette(
    paper = Color(0xFF111111),
    ink = Color(0xFFFAFAFA),
    muted = Color(0xFF858585),
    hairline = Color(0x1AFFFFFF),
    faint = Color(0x4DFAFAFA),
    placeholder = Color(0x80FAFAFA),
    track = Color(0x0FFFFFFF),
    barFill = Color(0x66FAFAFA),
    greyDot = Color(0x66858585),
    scrim = Color(0x99000000),
)

val WarmLightPalette = Palette(
    paper = Color(0xFFF6F1E7),
    ink = Color(0xFF261E18),
    muted = Color(0xFF6E6154),
    hairline = Color(0x1F261E18),
    faint = Color(0x47261E18),
    placeholder = Color(0x80261E18),
    track = Color(0x12261E18),
    barFill = Color(0x667D4427),
    greyDot = Color(0x666E6154),
    scrim = Color(0x52261E18),
    surfaceCard = Color(0xFFECE5D6),
    surfaceStrong = Color(0xFFE2D9C7),
    accent = Color(0xFF7D4427),
    onAccent = Color(0xFFFAF6EE),
    accentContainer = Color(0xFFE8DAC8),
    onAccentContainer = Color(0xFF3F2415),
    danger = Color(0xFFB84239),
)

val WarmDarkPalette = Palette(
    paper = Color(0xFF171310),
    ink = Color(0xFFF2EBE0),
    muted = Color(0xFFA19384),
    hairline = Color(0x21F2EBE0),
    faint = Color(0x47F2EBE0),
    placeholder = Color(0x80F2EBE0),
    track = Color(0x14F2EBE0),
    barFill = Color(0x80E6AB8A),
    greyDot = Color(0x66A19384),
    scrim = Color(0x99000000),
    surfaceCard = Color(0xFF221C17),
    surfaceStrong = Color(0xFF2C251E),
    accent = Color(0xFFE6AB8A),
    onAccent = Color(0xFF24150C),
    accentContainer = Color(0xFF3B2B20),
    onAccentContainer = Color(0xFFF5DFD0),
    danger = Color(0xFFF29188),
)

private val ExpressiveFallbackLight = lightColorScheme(
    primary = Color(0xFF4F378B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    background = Color(0xFFFEF7FF),
    onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFEF7FF),
    onSurface = Color(0xFF1D1B20),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2FA),
    surfaceContainer = Color(0xFFF3EDF7),
    surfaceContainerHigh = Color(0xFFECE6F0),
    surfaceContainerHighest = Color(0xFFE6E0E9),
    error = Color(0xFFB3261E),
)

private val ExpressiveFallbackDark = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE6E0E9),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color(0xFF0F0D13),
    surfaceContainerLow = Color(0xFF1D1B20),
    surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF2B2930),
    surfaceContainerHighest = Color(0xFF36343B),
    error = Color(0xFFF2B8B5),
)

private fun paletteFromScheme(scheme: ColorScheme, dark: Boolean): Palette = Palette(
    paper = scheme.surface,
    ink = scheme.onSurface,
    muted = scheme.onSurfaceVariant,
    hairline = scheme.outlineVariant.copy(alpha = if (dark) 0.45f else 0.7f),
    faint = scheme.onSurface.copy(alpha = 0.28f),
    placeholder = scheme.onSurfaceVariant.copy(alpha = 0.72f),
    track = scheme.surfaceContainerHighest,
    barFill = scheme.primary.copy(alpha = 0.45f),
    greyDot = scheme.outline,
    scrim = Color(0xFF000000).copy(alpha = if (dark) 0.56f else 0.32f),
    surfaceCard = scheme.surfaceContainerLow,
    surfaceStrong = scheme.surfaceContainerHigh,
    accent = scheme.primary,
    onAccent = scheme.onPrimary,
    accentContainer = scheme.secondaryContainer,
    onAccentContainer = scheme.onSecondaryContainer,
    danger = scheme.error,
)

private val EditorialTokens = DesignTokens(style = AppThemeStyle.Editorial)

private val ExpressiveTokens = DesignTokens(
    style = AppThemeStyle.Expressive,
    fontFamily = FontFamily.SansSerif,
    useRipple = true,
    useTonalCards = true,
    showBorderOnButtons = false,
    expressiveWeights = true,
    buttonShape = CircleShape,
    cardShape = RoundedCornerShape(24.dp),
    inputShape = RoundedCornerShape(16.dp),
    sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    cellShape = CircleShape,
    barShape = CircleShape,
    showSheetHandle = true,
)

private val WarmTokens = DesignTokens(
    style = AppThemeStyle.Warm,
    fontFamily = InterTight,
    useRipple = false,
    useTonalCards = false,
    showBorderOnButtons = true,
    expressiveWeights = false,
    buttonShape = RoundedCornerShape(10.dp),
    cardShape = RoundedCornerShape(14.dp),
    inputShape = RoundedCornerShape(10.dp),
    sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    cellShape = RoundedCornerShape(10.dp),
    barShape = RoundedCornerShape(3.dp),
    showSheetHandle = false,
)

val LocalPalette = staticCompositionLocalOf { LightPalette }
val LocalDesign = staticCompositionLocalOf { EditorialTokens }

val Paper: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.paper
val Ink: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ink
val Muted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
val Hairline: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.hairline
val Faint: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.faint
val Placeholder: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.placeholder
val Track: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.track
val BarFill: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.barFill
val GreyDot: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.greyDot
val Scrim: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.scrim
val SurfaceCard: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surfaceCard
val SurfaceStrong: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surfaceStrong
val Accent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onAccent
val AccentContainer: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accentContainer
val OnAccentContainer: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onAccentContainer
val Danger: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.danger

// Screen saver stays grey on black in every theme and mode.
val NightPaper = Color(0xFF000000)
val NightInk = Color(0xFF6B6B6B)

val Success = Color(0xFF009966)
val DotBlue = Color(0xFF00A6F4)
val DotGreen = Color(0xFF00BC7D)
val DotRose = Color(0xFFFF2056)
val DotViolet = Color(0xFF8E51FF)
val DotAmber = Color(0xFFFE9A00)
val DotOrange = Color(0xFFFF6900)
val DotIndigo = Color(0xFF615FFF)

val ItemColours = listOf(DotBlue, DotGreen, DotRose, DotViolet)
val ProjectColours = listOf(DotBlue, DotAmber, DotGreen)

/** Maps Editorial light weights onto native M3 Expressive weights when Expressive is active. */
private fun resolveWeight(weight: Int, expressive: Boolean): FontWeight =
    if (!expressive) FontWeight(weight)
    else when {
        weight <= 250 -> FontWeight.Normal
        weight <= 300 -> FontWeight.Normal
        else -> FontWeight.SemiBold
    }

@Composable
@ReadOnlyComposable
fun ts(
    size: Float,
    weight: Int = 300,
    color: Color = Ink,
    lh: Float = 1.45f,
    ls: Float = 0f,
    tnum: Boolean = false,
    strike: Boolean = false,
): TextStyle {
    val design = LocalDesign.current
    return TextStyle(
        fontFamily = design.fontFamily,
        fontWeight = resolveWeight(weight, design.expressiveWeights),
        fontSize = size.sp,
        lineHeight = (size * lh).sp,
        letterSpacing = if (design.isExpressive) (ls * 0.25f).sp else ls.sp,
        color = color,
        fontFeatureSettings = if (tnum) "tnum" else null,
        textDecoration = if (strike) TextDecoration.LineThrough else null,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

object Type {
    val status: TextStyle @Composable @ReadOnlyComposable get() = ts(12f, 400, Muted, tnum = true)
    val screenTitle: TextStyle @Composable @ReadOnlyComposable get() = ts(28f, if (LocalDesign.current.isExpressive) 400 else 300, Ink, ls = -0.5f)
    val capturedTitle: TextStyle @Composable @ReadOnlyComposable get() = ts(28f, if (LocalDesign.current.isExpressive) 400 else 300, Ink, lh = 1.08f, ls = -0.98f)
    val settingsTitle: TextStyle @Composable @ReadOnlyComposable get() = ts(28f, if (LocalDesign.current.isExpressive) 400 else 300, Ink, lh = 1.08f, ls = -0.98f)
    val section: TextStyle @Composable @ReadOnlyComposable get() = ts(24f, 400, Ink, lh = 1.15f, ls = -0.72f)
    val subhead: TextStyle @Composable @ReadOnlyComposable get() = ts(18f, 400, Ink, lh = 1.5556f)
    val body: TextStyle @Composable @ReadOnlyComposable get() = ts(17f, 300, Ink)
    val bodyMuted: TextStyle @Composable @ReadOnlyComposable get() = ts(17f, 300, Muted)
    val label: TextStyle @Composable @ReadOnlyComposable get() = ts(14f, 300, Ink)
    val labelMuted: TextStyle @Composable @ReadOnlyComposable get() = ts(14f, 300, Muted)
    val small: TextStyle @Composable @ReadOnlyComposable get() = ts(12f, 300, Muted, lh = 1.3333f)
    val caps: TextStyle @Composable @ReadOnlyComposable get() = ts(12f, 400, Muted, lh = 1.3333f, ls = 0.72f)
}

/** Follows [dark] mode and [style] (Editorial / Expressive / Warm). */
@Composable
fun PersonalSpaceTheme(
    dark: Boolean = isSystemInDarkTheme(),
    style: AppThemeStyle = AppThemeStyle.Editorial,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val tokens = when (style) {
        AppThemeStyle.Editorial -> EditorialTokens
        AppThemeStyle.Expressive -> ExpressiveTokens
        AppThemeStyle.Warm -> WarmTokens
    }
    val scheme: ColorScheme
    val palette: Palette
    when (style) {
        AppThemeStyle.Editorial -> {
            palette = if (dark) DarkPalette else LightPalette
            scheme = if (dark) {
                darkColorScheme(
                    primary = palette.ink, onPrimary = palette.paper, background = palette.paper, onBackground = palette.ink,
                    surface = palette.paper, onSurface = palette.ink, onSurfaceVariant = palette.muted, outline = palette.hairline,
                    surfaceContainerLow = palette.paper, surfaceContainer = palette.paper, surfaceContainerHigh = palette.paper,
                    surfaceContainerHighest = palette.paper, surfaceVariant = palette.paper,
                )
            } else {
                lightColorScheme(
                    primary = palette.ink, onPrimary = palette.paper, background = palette.paper, onBackground = palette.ink,
                    surface = palette.paper, onSurface = palette.ink, onSurfaceVariant = palette.muted, outline = palette.hairline,
                    surfaceContainerLow = palette.paper, surfaceContainer = palette.paper, surfaceContainerHigh = palette.paper,
                    surfaceContainerHighest = palette.paper, surfaceVariant = palette.paper,
                )
            }
        }
        AppThemeStyle.Expressive -> {
            scheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
                dark -> ExpressiveFallbackDark
                else -> ExpressiveFallbackLight
            }
            palette = paletteFromScheme(scheme, dark)
        }
        AppThemeStyle.Warm -> {
            palette = if (dark) WarmDarkPalette else WarmLightPalette
            scheme = if (dark) {
                darkColorScheme(
                    primary = palette.accent, onPrimary = palette.onAccent,
                    secondaryContainer = palette.accentContainer, onSecondaryContainer = palette.onAccentContainer,
                    background = palette.paper, onBackground = palette.ink,
                    surface = palette.paper, onSurface = palette.ink, onSurfaceVariant = palette.muted,
                    outline = palette.hairline,
                    surfaceContainerLow = palette.surfaceCard, surfaceContainer = palette.surfaceCard,
                    surfaceContainerHigh = palette.surfaceStrong, surfaceContainerHighest = palette.surfaceStrong,
                    surfaceVariant = palette.surfaceCard, error = palette.danger,
                )
            } else {
                lightColorScheme(
                    primary = palette.accent, onPrimary = palette.onAccent,
                    secondaryContainer = palette.accentContainer, onSecondaryContainer = palette.onAccentContainer,
                    background = palette.paper, onBackground = palette.ink,
                    surface = palette.paper, onSurface = palette.ink, onSurfaceVariant = palette.muted,
                    outline = palette.hairline,
                    surfaceContainerLow = palette.surfaceCard, surfaceContainer = palette.surfaceCard,
                    surfaceContainerHigh = palette.surfaceStrong, surfaceContainerHighest = palette.surfaceStrong,
                    surfaceVariant = palette.surfaceCard, error = palette.danger,
                )
            }
        }
    }
    CompositionLocalProvider(LocalPalette provides palette, LocalDesign provides tokens) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(LocalContentColor provides palette.ink, content = content)
        }
    }
}
