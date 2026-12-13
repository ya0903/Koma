package com.koma.client.ui.theme

import androidx.compose.ui.graphics.Color

// Koma signature navy palette (kept for brand continuity — launcher icon, EPUB "Koma Navy" theme)
val KomaNavy900 = Color(0xFF0B1E3F)
val KomaNavy800 = Color(0xFF12294F)
val KomaNavy700 = Color(0xFF1A3A6C)
val KomaNavy500 = Color(0xFF4A90E2)
val KomaNavy200 = Color(0xFFB6D1F5)
val KomaNavy100 = Color(0xFFE3EEFB)

val KomaInk900 = Color(0xFF0A0E17)
val KomaInk800 = Color(0xFF121723)
val KomaInk100 = Color(0xFFF3F5FA)

// --- v0.2 "Ink" scheme -------------------------------------------------------
// Dark: near-black blue-ink surfaces with tonal steps, periwinkle primary,
// warm amber tertiary used for progress + "new" accents.

internal object InkDark {
    val background = Color(0xFF0C0F16)
    val surface = Color(0xFF0C0F16)
    val surfaceLowest = Color(0xFF080A0F)
    val surfaceLow = Color(0xFF11151D)
    val surfaceContainer = Color(0xFF151A24)
    val surfaceHigh = Color(0xFF1B2130)
    val surfaceHighest = Color(0xFF232A3A)
    val surfaceVariant = Color(0xFF1E2433)

    val primary = Color(0xFFA8C1FF)
    val onPrimary = Color(0xFF0B1B3F)
    val primaryContainer = Color(0xFF233A73)
    val onPrimaryContainer = Color(0xFFDCE6FF)

    val secondary = Color(0xFFC3CBE0)
    val onSecondary = Color(0xFF1C2333)
    val secondaryContainer = Color(0xFF2B3346)
    val onSecondaryContainer = Color(0xFFDDE3F3)

    val tertiary = Color(0xFFFFB877)
    val onTertiary = Color(0xFF3A1F00)
    val tertiaryContainer = Color(0xFF5A3510)
    val onTertiaryContainer = Color(0xFFFFDCBF)

    val onSurface = Color(0xFFE6E9F2)
    val onSurfaceVariant = Color(0xFFA2A9BA)
    val outline = Color(0xFF4A5366)
    val outlineVariant = Color(0xFF262D3B)
    val error = Color(0xFFFFB4AB)
}

internal object InkAmoled {
    val background = Color(0xFF000000)
    val surface = Color(0xFF000000)
    val surfaceLowest = Color(0xFF000000)
    val surfaceLow = Color(0xFF090A0D)
    val surfaceContainer = Color(0xFF0E1015)
    val surfaceHigh = Color(0xFF14171E)
    val surfaceHighest = Color(0xFF1B1F28)
    val surfaceVariant = Color(0xFF14171E)
}

internal object InkLight {
    val background = Color(0xFFF7F8FC)
    val surface = Color(0xFFF7F8FC)
    val surfaceLowest = Color(0xFFFFFFFF)
    val surfaceLow = Color(0xFFF1F3F9)
    val surfaceContainer = Color(0xFFEBEEF5)
    val surfaceHigh = Color(0xFFE4E8F1)
    val surfaceHighest = Color(0xFFDDE2EC)
    val surfaceVariant = Color(0xFFE1E5EF)

    val primary = Color(0xFF2F4FA8)
    val onPrimary = Color(0xFFFFFFFF)
    val primaryContainer = Color(0xFFDCE4FF)
    val onPrimaryContainer = Color(0xFF0B1B3F)

    val secondary = Color(0xFF545E76)
    val onSecondary = Color(0xFFFFFFFF)
    val secondaryContainer = Color(0xFFDDE3F3)
    val onSecondaryContainer = Color(0xFF151C2C)

    val tertiary = Color(0xFFA85A00)
    val onTertiary = Color(0xFFFFFFFF)
    val tertiaryContainer = Color(0xFFFFDCBF)
    val onTertiaryContainer = Color(0xFF2F1500)

    val onSurface = Color(0xFF121620)
    val onSurfaceVariant = Color(0xFF555D70)
    val outline = Color(0xFF8A92A5)
    val outlineVariant = Color(0xFFC9CFDC)
    val error = Color(0xFFBA1A1A)
}
