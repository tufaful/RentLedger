package com.example.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.common.LocalizationHelper

val LocalDatePattern = compositionLocalOf { "dd MMM yyyy" }

@Immutable
data class LedgerThemeStyle(
    val isClassicIos: Boolean = false,
    val isDark: Boolean = false,
    val pinstripeBase: Color = Color.Unspecified,
    val pinstripeLine: Color = Color.Unspecified,
    val cardTop: Color = Color.Unspecified,
    val cardBottom: Color = Color.Unspecified,
    val cardBorder: Color = Color.Unspecified,
    val cardElevation: Dp = 0.dp,
    val cardBevelHighlight: Color = Color.Unspecified,
    val topBarTop: Color = Color.Unspecified,
    val topBarMid: Color = Color.Unspecified,
    val topBarLowerStart: Color = Color.Unspecified,
    val topBarBottom: Color = Color.Unspecified,
    val topBarContent: Color = Color.Unspecified,
    val topBarSubContent: Color = Color.Unspecified,
    val topBarDivider: Color = Color.Unspecified,
    val heroTop: Color = Color.Unspecified,
    val heroMid: Color = Color.Unspecified,
    val heroLowerStart: Color = Color.Unspecified,
    val heroBottom: Color = Color.Unspecified,
    val heroBorder: Color = Color.Unspecified,
    val heroContent: Color = Color.Unspecified,
    val dividerThickness: Dp = 1.dp,
    val buttonGlossTop: Color = Color.Unspecified,
    val buttonGlossMid: Color = Color.Unspecified,
    val buttonGlossLowerStart: Color = Color.Unspecified,
    val buttonGlossBottom: Color = Color.Unspecified,
    val buttonBorder: Color = Color.Unspecified,
    val navBarTop: Color = Color.Unspecified,
    val navBarMid: Color = Color.Unspecified,
    val navBarLowerStart: Color = Color.Unspecified,
    val navBarBottom: Color = Color.Unspecified,
    val navBarActive: Color = Color.Unspecified,
    val navBarInactive: Color = Color.Unspecified
)

val LocalLedgerStyle = staticCompositionLocalOf { LedgerThemeStyle() }

object AppSpacing {
    val ScreenHorizontal = 16.dp
    val ScreenVertical = 14.dp
    val SectionGap = 14.dp
    val CardPadding = 16.dp
    val CompactCardPadding = 12.dp
    val ItemGap = 8.dp
    val RowGap = 10.dp
}


private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    surfaceDim = LightSurfaceDim,
    surfaceBright = LightSurfaceBright,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary
)

private val EmeraldLightColorScheme = lightColorScheme(
    primary = EmeraldLightPrimary,
    onPrimary = EmeraldLightOnPrimary,
    primaryContainer = EmeraldLightPrimaryContainer,
    onPrimaryContainer = EmeraldLightOnPrimaryContainer,
    secondary = EmeraldLightSecondary,
    onSecondary = EmeraldLightOnSecondary,
    secondaryContainer = EmeraldLightSecondaryContainer,
    onSecondaryContainer = EmeraldLightOnSecondaryContainer,
    tertiary = EmeraldLightTertiary,
    onTertiary = EmeraldLightOnTertiary,
    tertiaryContainer = EmeraldLightTertiaryContainer,
    onTertiaryContainer = EmeraldLightOnTertiaryContainer,
    error = EmeraldLightError,
    onError = EmeraldLightOnError,
    errorContainer = EmeraldLightErrorContainer,
    onErrorContainer = EmeraldLightOnErrorContainer,
    background = EmeraldLightBackground,
    onBackground = EmeraldLightOnBackground,
    surface = EmeraldLightSurface,
    onSurface = EmeraldLightOnSurface,
    surfaceVariant = EmeraldLightSurfaceVariant,
    onSurfaceVariant = EmeraldLightOnSurfaceVariant,
    outline = EmeraldLightOutline,
    outlineVariant = EmeraldLightOutlineVariant,
    surfaceContainerLowest = EmeraldLightSurfaceContainerLowest,
    surfaceContainerLow = EmeraldLightSurfaceContainerLow,
    surfaceContainer = EmeraldLightSurfaceContainer,
    surfaceContainerHigh = EmeraldLightSurfaceContainerHigh,
    surfaceContainerHighest = EmeraldLightSurfaceContainerHighest,
    surfaceDim = EmeraldLightSurfaceDim,
    surfaceBright = EmeraldLightSurfaceBright,
    inverseSurface = EmeraldLightInverseSurface,
    inverseOnSurface = EmeraldLightInverseOnSurface,
    inversePrimary = EmeraldLightInversePrimary
)

private val EmeraldDarkColorScheme = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = EmeraldDarkOnPrimary,
    primaryContainer = EmeraldDarkPrimaryContainer,
    onPrimaryContainer = EmeraldDarkOnPrimaryContainer,
    secondary = EmeraldDarkSecondary,
    onSecondary = EmeraldDarkOnSecondary,
    secondaryContainer = EmeraldDarkSecondaryContainer,
    onSecondaryContainer = EmeraldDarkOnSecondaryContainer,
    tertiary = EmeraldDarkTertiary,
    onTertiary = EmeraldDarkOnTertiary,
    tertiaryContainer = EmeraldDarkTertiaryContainer,
    onTertiaryContainer = EmeraldDarkOnTertiaryContainer,
    error = EmeraldDarkError,
    onError = EmeraldDarkOnError,
    errorContainer = EmeraldDarkErrorContainer,
    onErrorContainer = EmeraldDarkOnErrorContainer,
    background = EmeraldDarkBackground,
    onBackground = EmeraldDarkOnBackground,
    surface = EmeraldDarkSurface,
    onSurface = EmeraldDarkOnSurface,
    surfaceVariant = EmeraldDarkSurfaceVariant,
    onSurfaceVariant = EmeraldDarkOnSurfaceVariant,
    outline = EmeraldDarkOutline,
    outlineVariant = EmeraldDarkOutlineVariant,
    surfaceContainerLowest = EmeraldDarkSurfaceContainerLowest,
    surfaceContainerLow = EmeraldDarkSurfaceContainerLow,
    surfaceContainer = EmeraldDarkSurfaceContainer,
    surfaceContainerHigh = EmeraldDarkSurfaceContainerHigh,
    surfaceContainerHighest = EmeraldDarkSurfaceContainerHighest,
    surfaceDim = EmeraldDarkSurfaceDim,
    surfaceBright = EmeraldDarkSurfaceBright,
    inverseSurface = EmeraldDarkInverseSurface,
    inverseOnSurface = EmeraldDarkInverseOnSurface,
    inversePrimary = EmeraldDarkInversePrimary
)

private val ClassicIosLightColorScheme = lightColorScheme(
    primary = ClassicIosLightPrimary,
    onPrimary = ClassicIosLightOnPrimary,
    primaryContainer = ClassicIosLightPrimaryContainer,
    onPrimaryContainer = ClassicIosLightOnPrimaryContainer,
    secondary = ClassicIosLightSecondary,
    onSecondary = ClassicIosLightOnSecondary,
    secondaryContainer = ClassicIosLightSecondaryContainer,
    onSecondaryContainer = ClassicIosLightOnSecondaryContainer,
    tertiary = ClassicIosLightTertiary,
    onTertiary = ClassicIosLightOnTertiary,
    tertiaryContainer = ClassicIosLightTertiaryContainer,
    onTertiaryContainer = ClassicIosLightOnTertiaryContainer,
    error = ClassicIosLightError,
    onError = ClassicIosLightOnError,
    errorContainer = ClassicIosLightErrorContainer,
    onErrorContainer = ClassicIosLightOnErrorContainer,
    background = ClassicIosLightBackground,
    onBackground = ClassicIosLightOnBackground,
    surface = ClassicIosLightSurface,
    onSurface = ClassicIosLightOnSurface,
    surfaceVariant = ClassicIosLightSurfaceVariant,
    onSurfaceVariant = ClassicIosLightOnSurfaceVariant,
    outline = ClassicIosLightOutline,
    outlineVariant = ClassicIosLightOutlineVariant,
    surfaceContainerLowest = ClassicIosLightSurfaceContainerLowest,
    surfaceContainerLow = ClassicIosLightSurfaceContainerLow,
    surfaceContainer = ClassicIosLightSurfaceContainer,
    surfaceContainerHigh = ClassicIosLightSurfaceContainerHigh,
    surfaceContainerHighest = ClassicIosLightSurfaceContainerHighest,
    surfaceDim = ClassicIosLightSurfaceDim,
    surfaceBright = ClassicIosLightSurfaceBright,
    inverseSurface = ClassicIosLightInverseSurface,
    inverseOnSurface = ClassicIosLightInverseOnSurface,
    inversePrimary = ClassicIosLightInversePrimary
)

private val ClassicIosDarkColorScheme = darkColorScheme(
    primary = ClassicIosDarkPrimary,
    onPrimary = ClassicIosDarkOnPrimary,
    primaryContainer = ClassicIosDarkPrimaryContainer,
    onPrimaryContainer = ClassicIosDarkOnPrimaryContainer,
    secondary = ClassicIosDarkSecondary,
    onSecondary = ClassicIosDarkOnSecondary,
    secondaryContainer = ClassicIosDarkSecondaryContainer,
    onSecondaryContainer = ClassicIosDarkOnSecondaryContainer,
    tertiary = ClassicIosDarkTertiary,
    onTertiary = ClassicIosDarkOnTertiary,
    tertiaryContainer = ClassicIosDarkTertiaryContainer,
    onTertiaryContainer = ClassicIosDarkOnTertiaryContainer,
    error = ClassicIosDarkError,
    onError = ClassicIosDarkOnError,
    errorContainer = ClassicIosDarkErrorContainer,
    onErrorContainer = ClassicIosDarkOnErrorContainer,
    background = ClassicIosDarkBackground,
    onBackground = ClassicIosDarkOnBackground,
    surface = ClassicIosDarkSurface,
    onSurface = ClassicIosDarkOnSurface,
    surfaceVariant = ClassicIosDarkSurfaceVariant,
    onSurfaceVariant = ClassicIosDarkOnSurfaceVariant,
    outline = ClassicIosDarkOutline,
    outlineVariant = ClassicIosDarkOutlineVariant,
    surfaceContainerLowest = ClassicIosDarkSurfaceContainerLowest,
    surfaceContainerLow = ClassicIosDarkSurfaceContainerLow,
    surfaceContainer = ClassicIosDarkSurfaceContainer,
    surfaceContainerHigh = ClassicIosDarkSurfaceContainerHigh,
    surfaceContainerHighest = ClassicIosDarkSurfaceContainerHighest,
    surfaceDim = ClassicIosDarkSurfaceDim,
    surfaceBright = ClassicIosDarkSurfaceBright,
    inverseSurface = ClassicIosDarkInverseSurface,
    inverseOnSurface = ClassicIosDarkInverseOnSurface,
    inversePrimary = ClassicIosDarkInversePrimary
)

val RentLedgerShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

val ClassicIosShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

enum class ThemeMode {
    LIGHT, DARK, SYSTEM
}

enum class AppTheme {
    BURGUNDY, EMERALD, CLASSIC_IOS
}

@Composable
fun RentLedgerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    appTheme: AppTheme = AppTheme.BURGUNDY,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = when (appTheme) {
        AppTheme.BURGUNDY -> if (isDark) DarkColorScheme else LightColorScheme
        AppTheme.EMERALD -> if (isDark) EmeraldDarkColorScheme else EmeraldLightColorScheme
        AppTheme.CLASSIC_IOS -> if (isDark) ClassicIosDarkColorScheme else ClassicIosLightColorScheme
    }
    val shapes = if (appTheme == AppTheme.CLASSIC_IOS) ClassicIosShapes else RentLedgerShapes
    val ledgerStyle = when {
        appTheme == AppTheme.CLASSIC_IOS && !isDark -> LedgerThemeStyle(
            isClassicIos = true,
            isDark = false,
            pinstripeBase = ClassicIosLightPinstripeBase,
            pinstripeLine = ClassicIosLightPinstripeLine,
            cardTop = ClassicIosLightCardTop,
            cardBottom = ClassicIosLightCardBottom,
            cardBorder = ClassicIosLightCardBorder,
            cardElevation = 3.dp,
            cardBevelHighlight = Color.White.copy(alpha = 0.72f),
            topBarTop = ClassicIosLightTopBarTop,
            topBarMid = ClassicIosLightTopBarMid,
            topBarLowerStart = ClassicIosLightTopBarLowerStart,
            topBarBottom = ClassicIosLightTopBarBottom,
            topBarContent = Color.White,
            topBarSubContent = Color.White.copy(alpha = 0.88f),
            topBarDivider = Color(0xFF284366),
            heroTop = ClassicIosLightHeroTop,
            heroMid = ClassicIosLightHeroMid,
            heroLowerStart = ClassicIosLightHeroLowerStart,
            heroBottom = ClassicIosLightHeroBottom,
            heroBorder = ClassicIosLightHeroBorder,
            heroContent = Color.White,
            dividerThickness = 0.75.dp,
            buttonGlossTop = ClassicIosLightButtonTop,
            buttonGlossMid = ClassicIosLightButtonMid,
            buttonGlossLowerStart = ClassicIosLightButtonLowerStart,
            buttonGlossBottom = ClassicIosLightButtonBottom,
            buttonBorder = ClassicIosLightButtonBorder,
            navBarTop = ClassicIosLightNavTop,
            navBarMid = ClassicIosLightNavMid,
            navBarLowerStart = ClassicIosLightNavLowerStart,
            navBarBottom = ClassicIosLightNavBottom,
            navBarActive = ClassicIosLightNavActive,
            navBarInactive = ClassicIosLightNavInactive
        )
        appTheme == AppTheme.CLASSIC_IOS && isDark -> LedgerThemeStyle(
            isClassicIos = true,
            isDark = true,
            pinstripeBase = ClassicIosDarkPinstripeBase,
            pinstripeLine = ClassicIosDarkPinstripeLine,
            cardTop = ClassicIosDarkCardTop,
            cardBottom = ClassicIosDarkCardBottom,
            cardBorder = ClassicIosDarkCardBorder,
            cardElevation = 4.dp,
            cardBevelHighlight = Color.White.copy(alpha = 0.12f),
            topBarTop = ClassicIosDarkTopBarTop,
            topBarMid = ClassicIosDarkTopBarMid,
            topBarLowerStart = ClassicIosDarkTopBarLowerStart,
            topBarBottom = ClassicIosDarkTopBarBottom,
            topBarContent = Color(0xFFF2F6FC),
            topBarSubContent = Color(0xFFC3CEE0),
            topBarDivider = Color(0xFF070A0E),
            heroTop = ClassicIosDarkHeroTop,
            heroMid = ClassicIosDarkHeroMid,
            heroLowerStart = ClassicIosDarkHeroLowerStart,
            heroBottom = ClassicIosDarkHeroBottom,
            heroBorder = ClassicIosDarkHeroBorder,
            heroContent = Color(0xFFF5F8FD),
            dividerThickness = 0.75.dp,
            buttonGlossTop = ClassicIosDarkButtonTop,
            buttonGlossMid = ClassicIosDarkButtonMid,
            buttonGlossLowerStart = ClassicIosDarkButtonLowerStart,
            buttonGlossBottom = ClassicIosDarkButtonBottom,
            buttonBorder = ClassicIosDarkButtonBorder,
            navBarTop = ClassicIosDarkNavTop,
            navBarMid = ClassicIosDarkNavMid,
            navBarLowerStart = ClassicIosDarkNavLowerStart,
            navBarBottom = ClassicIosDarkNavBottom,
            navBarActive = ClassicIosDarkNavActive,
            navBarInactive = ClassicIosDarkNavInactive
        )
        else -> LedgerThemeStyle(isClassicIos = false, isDark = isDark)
    }

    val isBengali = LocalizationHelper.isCurrentLocaleBengali()
    CompositionLocalProvider(LocalLedgerStyle provides ledgerStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = rentLedgerTypography(isBengali),
            shapes = shapes,
            content = content
        )
    }
}

@Composable
fun ledgerScaffoldContainerColor(): Color =
    if (LocalLedgerStyle.current.isClassicIos) Color.Transparent else MaterialTheme.colorScheme.background

@Composable
fun Modifier.ledgerBackdrop(): Modifier {
    val style = LocalLedgerStyle.current
    val fallback = MaterialTheme.colorScheme.background
    return drawBehind {
        if (!style.isClassicIos) {
            drawRect(color = fallback)
            return@drawBehind
        }
        drawRect(color = style.pinstripeBase)
        val stripeWidthPx = 2.dp.toPx().coerceAtLeast(2f)
        val periodPx = 6.dp.toPx().coerceAtLeast(6f)
        var x = 0f
        while (x < size.width) {
            drawRect(
                color = style.pinstripeLine,
                topLeft = Offset(x, 0f),
                size = androidx.compose.ui.geometry.Size(stripeWidthPx, size.height)
            )
            x += periodPx
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (style.isDark) {
                    listOf(Color.White.copy(alpha = 0.05f), Color.Transparent, Color.Black.copy(alpha = 0.24f))
                } else {
                    listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.10f))
                }
            )
        )
    }
}

/**
 * Authentic iOS 6 dual-band wet glass sheen for navigation bars.
 */
@Composable
fun Modifier.glossyTopBarBackground(): Modifier {
    val style = LocalLedgerStyle.current
    val fallback = MaterialTheme.colorScheme.surface
    return drawBehind {
        if (!style.isClassicIos) {
            drawRect(color = fallback)
            return@drawBehind
        }
        val splitY = size.height * 0.50f
        // Upper bright glass reflection band
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.topBarTop, style.topBarMid),
                startY = 0f,
                endY = splitY
            ),
            size = androidx.compose.ui.geometry.Size(size.width, splitY)
        )
        // Lower deep saturated glass band
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.topBarLowerStart, style.topBarBottom),
                startY = splitY,
                endY = size.height
            ),
            topLeft = Offset(0f, splitY),
            size = androidx.compose.ui.geometry.Size(size.width, size.height - splitY)
        )
        // Subtle glass specular highlight line at very top
        drawLine(
            color = Color.White.copy(alpha = if (style.isDark) 0.16f else 0.34f),
            start = Offset(0f, 0.75.dp.toPx()),
            end = Offset(size.width, 0.75.dp.toPx()),
            strokeWidth = 0.75.dp.toPx()
        )
        // Soft horizon line dividing upper/lower gloss planes
        drawLine(
            color = Color.White.copy(alpha = if (style.isDark) 0.05f else 0.12f),
            start = Offset(0f, splitY),
            end = Offset(size.width, splitY),
            strokeWidth = 0.5.dp.toPx()
        )
    }
}

/**
 * Authentic iOS 6 glossy dark carbon-glass tab bar (used in both Light & Dark modes).
 */
@Composable
fun Modifier.glossyNavBarBackground(): Modifier {
    val style = LocalLedgerStyle.current
    val fallback = MaterialTheme.colorScheme.surface
    return drawBehind {
        if (!style.isClassicIos) {
            drawRect(color = fallback)
            return@drawBehind
        }
        val splitY = size.height * 0.48f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.navBarTop, style.navBarMid),
                startY = 0f,
                endY = splitY
            ),
            size = androidx.compose.ui.geometry.Size(size.width, splitY)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.navBarLowerStart, style.navBarBottom),
                startY = splitY,
                endY = size.height
            ),
            topLeft = Offset(0f, splitY),
            size = androidx.compose.ui.geometry.Size(size.width, size.height - splitY)
        )
        // Bright chrome specular rim at top of tab bar
        drawLine(
            color = Color.White.copy(alpha = if (style.isDark) 0.18f else 0.30f),
            start = Offset(0f, 0.75.dp.toPx()),
            end = Offset(size.width, 0.75.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        // Crisp center horizon sheen
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(0f, splitY),
            end = Offset(size.width, splitY),
            strokeWidth = 0.5.dp.toPx()
        )
    }
}

/**
 * Subtle porcelain / smoked-glass vertical sheen with top bevel highlight for grouped cards.
 */
@Composable
fun Modifier.glossyCardBackground(
    fallbackColor: Color,
    useOverride: Boolean = false
): Modifier {
    val style = LocalLedgerStyle.current
    return drawBehind {
        if (!style.isClassicIos || useOverride) {
            drawRect(color = fallbackColor)
            return@drawBehind
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.cardTop, style.cardBottom)
            )
        )
        // Restrained porcelain reflection across top ~20% of the card
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (style.isDark) 0.05f else 0.42f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.20f
            ),
            size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.20f)
        )
        // Inner top specular rim line
        drawLine(
            color = style.cardBevelHighlight,
            start = Offset(10.dp.toPx(), 1.dp.toPx()),
            end = Offset(size.width - 10.dp.toPx(), 1.dp.toPx()),
            strokeWidth = 0.75.dp.toPx()
        )
    }
}

/**
 * Rich wet-glass iOS 6 steel-blue panel used for primary hero summary cards.
 */
@Composable
fun Modifier.glossyHeroBackground(): Modifier {
    val style = LocalLedgerStyle.current
    val fallback = MaterialTheme.colorScheme.primaryContainer
    return drawBehind {
        if (!style.isClassicIos) {
            drawRect(color = fallback)
            return@drawBehind
        }
        val splitY = size.height * 0.44f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.heroTop, style.heroMid),
                startY = 0f,
                endY = splitY
            ),
            size = androidx.compose.ui.geometry.Size(size.width, splitY)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.heroLowerStart, style.heroBottom),
                startY = splitY,
                endY = size.height
            ),
            topLeft = Offset(0f, splitY),
            size = androidx.compose.ui.geometry.Size(size.width, size.height - splitY)
        )
        // Restrained wet-glass sheen along upper half
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (style.isDark) 0.14f else 0.22f),
                    Color.White.copy(alpha = 0.02f)
                ),
                startY = 0f,
                endY = splitY
            ),
            size = androidx.compose.ui.geometry.Size(size.width, splitY)
        )
        // Subtle top specular hairline
        drawLine(
            color = Color.White.copy(alpha = if (style.isDark) 0.20f else 0.36f),
            start = Offset(10.dp.toPx(), 1.dp.toPx()),
            end = Offset(size.width - 10.dp.toPx(), 1.dp.toPx()),
            strokeWidth = 0.75.dp.toPx()
        )
        // Subtle mid-horizon glint
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(0f, splitY),
            end = Offset(size.width, splitY),
            strokeWidth = 0.5.dp.toPx()
        )
    }
}

/**
 * Dual-phase aqua-blue glossy button sheen (classic iOS 6 action button).
 */
@Composable
fun Modifier.glossyButtonBackground(): Modifier {
    val style = LocalLedgerStyle.current
    val fallback = MaterialTheme.colorScheme.primary
    return drawBehind {
        if (!style.isClassicIos) {
            drawRect(color = fallback)
            return@drawBehind
        }
        val splitY = size.height * 0.48f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.buttonGlossTop, style.buttonGlossMid),
                startY = 0f,
                endY = splitY
            ),
            size = androidx.compose.ui.geometry.Size(size.width, splitY)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(style.buttonGlossLowerStart, style.buttonGlossBottom),
                startY = splitY,
                endY = size.height
            ),
            topLeft = Offset(0f, splitY),
            size = androidx.compose.ui.geometry.Size(size.width, size.height - splitY)
        )
        drawLine(
            color = Color.White.copy(alpha = 0.52f),
            start = Offset(6.dp.toPx(), 0.75.dp.toPx()),
            end = Offset(size.width - 6.dp.toPx(), 0.75.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
    }
}

/**
 * Glossy squircle top sheen for Classic iOS icon badges (like iOS 6 Settings icons).
 */
fun Modifier.glossyBadgeSheen(): Modifier = drawBehind {
    val splitY = size.height * 0.50f
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.05f)),
            startY = 0f,
            endY = splitY
        ),
        size = androidx.compose.ui.geometry.Size(size.width, splitY)
    )
    drawLine(
        color = Color.White.copy(alpha = 0.34f),
        start = Offset(4.dp.toPx(), 0.75.dp.toPx()),
        end = Offset(size.width - 4.dp.toPx(), 0.75.dp.toPx()),
        strokeWidth = 0.5.dp.toPx()
    )
}
