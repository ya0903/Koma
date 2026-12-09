package com.koma.client.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val KomaDarkColors = darkColorScheme(
    primary = InkDark.primary,
    onPrimary = InkDark.onPrimary,
    primaryContainer = InkDark.primaryContainer,
    onPrimaryContainer = InkDark.onPrimaryContainer,
    secondary = InkDark.secondary,
    onSecondary = InkDark.onSecondary,
    secondaryContainer = InkDark.secondaryContainer,
    onSecondaryContainer = InkDark.onSecondaryContainer,
    tertiary = InkDark.tertiary,
    onTertiary = InkDark.onTertiary,
    tertiaryContainer = InkDark.tertiaryContainer,
    onTertiaryContainer = InkDark.onTertiaryContainer,
    background = InkDark.background,
    onBackground = InkDark.onSurface,
    surface = InkDark.surface,
    onSurface = InkDark.onSurface,
    surfaceVariant = InkDark.surfaceVariant,
    onSurfaceVariant = InkDark.onSurfaceVariant,
    surfaceContainerLowest = InkDark.surfaceLowest,
    surfaceContainerLow = InkDark.surfaceLow,
    surfaceContainer = InkDark.surfaceContainer,
    surfaceContainerHigh = InkDark.surfaceHigh,
    surfaceContainerHighest = InkDark.surfaceHighest,
    surfaceBright = InkDark.surfaceHighest,
    surfaceDim = InkDark.surfaceLowest,
    outline = InkDark.outline,
    outlineVariant = InkDark.outlineVariant,
    error = InkDark.error,
)

private val KomaAmoledColors = KomaDarkColors.copy(
    background = InkAmoled.background,
    surface = InkAmoled.surface,
    surfaceVariant = InkAmoled.surfaceVariant,
    surfaceContainerLowest = InkAmoled.surfaceLowest,
    surfaceContainerLow = InkAmoled.surfaceLow,
    surfaceContainer = InkAmoled.surfaceContainer,
    surfaceContainerHigh = InkAmoled.surfaceHigh,
    surfaceContainerHighest = InkAmoled.surfaceHighest,
    surfaceDim = InkAmoled.surfaceLowest,
)

private val KomaLightColors = lightColorScheme(
    primary = InkLight.primary,
    onPrimary = InkLight.onPrimary,
    primaryContainer = InkLight.primaryContainer,
    onPrimaryContainer = InkLight.onPrimaryContainer,
    secondary = InkLight.secondary,
    onSecondary = InkLight.onSecondary,
    secondaryContainer = InkLight.secondaryContainer,
    onSecondaryContainer = InkLight.onSecondaryContainer,
    tertiary = InkLight.tertiary,
    onTertiary = InkLight.onTertiary,
    tertiaryContainer = InkLight.tertiaryContainer,
    onTertiaryContainer = InkLight.onTertiaryContainer,
    background = InkLight.background,
    onBackground = InkLight.onSurface,
    surface = InkLight.surface,
    onSurface = InkLight.onSurface,
    surfaceVariant = InkLight.surfaceVariant,
    onSurfaceVariant = InkLight.onSurfaceVariant,
    surfaceContainerLowest = InkLight.surfaceLowest,
    surfaceContainerLow = InkLight.surfaceLow,
    surfaceContainer = InkLight.surfaceContainer,
    surfaceContainerHigh = InkLight.surfaceHigh,
    surfaceContainerHighest = InkLight.surfaceHighest,
    surfaceBright = InkLight.surfaceLowest,
    surfaceDim = InkLight.surfaceHighest,
    outline = InkLight.outline,
    outlineVariant = InkLight.outlineVariant,
    error = InkLight.error,
)

val KomaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** True when the active scheme is a dark one (incl. AMOLED and dynamic dark). */
val LocalIsDarkTheme = staticCompositionLocalOf { true }

@Composable
fun KomaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            val dyn = if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            if (darkTheme && amoled) dyn.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
            ) else dyn
        }
        darkTheme && amoled -> KomaAmoledColors
        darkTheme -> KomaDarkColors
        else -> KomaLightColors
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KomaTypography,
            shapes = KomaShapes,
            content = content,
        )
    }
}

/**
 * Readers sit on a black/grey page background regardless of app theme, so their chrome
 * (overlay, sheets, end page) always uses the dark palette. Keeps the user's dark/AMOLED/dynamic
 * choice when the app is already dark.
 */
@Composable
fun ReaderTheme(content: @Composable () -> Unit) {
    if (LocalIsDarkTheme.current) {
        content()
    } else {
        CompositionLocalProvider(LocalIsDarkTheme provides true) {
            MaterialTheme(
                colorScheme = KomaDarkColors,
                typography = KomaTypography,
                shapes = KomaShapes,
                content = content,
            )
        }
    }
}
