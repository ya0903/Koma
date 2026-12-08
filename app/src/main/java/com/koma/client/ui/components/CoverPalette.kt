package com.koma.client.ui.components

import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import com.koma.client.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Colours pulled from a cover, Symfonium-style "adaptive primary".
 * [accent] is a saturated swatch safe for buttons; [onAccent] its readable foreground;
 * [muted] a dark tone for card washes/backdrops.
 */
@Immutable
data class CoverColors(
    val accent: Color,
    val onAccent: Color,
    val muted: Color,
)

private object CoverPaletteCache {
    val cache = LruCache<String, CoverColors>(128)
}

suspend fun extractCoverColors(context: Context, url: String): CoverColors? {
    CoverPaletteCache.cache.get(url)?.let { return it }
    return withContext(Dispatchers.IO) {
        runCatching {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(Size(160, 240))
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
            val bitmap = result.image.toBitmap()
            val palette = withContext(Dispatchers.Default) { Palette.from(bitmap).maximumColorCount(16).generate() }
            val accentSwatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.dominantSwatch
                ?: return@runCatching null
            val mutedSwatch = palette.darkMutedSwatch ?: palette.mutedSwatch ?: palette.darkVibrantSwatch ?: accentSwatch
            var accent = Color(accentSwatch.rgb)
            // Keep accents out of the mud: lift very dark accents so buttons stay legible on dark UI.
            if (accent.luminance() < 0.12f) accent = Color.White.copy(alpha = 0.35f).compositeOver(accent)
            val onAccent = if (accent.luminance() > 0.45f) Color(0xFF101318) else Color.White
            CoverColors(accent = accent, onAccent = onAccent, muted = Color(mutedSwatch.rgb))
        }.getOrNull()?.also { CoverPaletteCache.cache.put(url, it) }
    }
}

/** Returns cover-derived colours once extracted; null while loading or when [url] is null. */
@Composable
fun rememberCoverColors(url: String?): CoverColors? {
    val context = LocalContext.current
    var colors by remember(url) { mutableStateOf(url?.let { CoverPaletteCache.cache.get(it) }) }
    LaunchedEffect(url) {
        if (url != null && colors == null) colors = extractCoverColors(context, url)
    }
    val dark = LocalIsDarkTheme.current
    return remember(colors, dark) { colors?.let { if (dark) it else it.forLightTheme() } }
}

/**
 * On a light background a bright swatch (yellow, cyan, pale pink) used as text or a thin bar
 * is unreadable. Darken the accent until it reaches ~4.5:1 against white.
 */
internal fun CoverColors.forLightTheme(): CoverColors {
    var a = accent
    var guard = 0
    while (a.luminance() > 0.18f && guard++ < 12) {
        a = Color(a.red * 0.85f, a.green * 0.85f, a.blue * 0.85f, 1f)
    }
    if (a == accent) return this
    return copy(accent = a, onAccent = Color.White)
}
