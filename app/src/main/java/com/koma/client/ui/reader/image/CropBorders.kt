package com.koma.client.ui.reader.image

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.abs

/**
 * Finds the content rectangle inside uniform white/black margins.
 *
 * Works on a row-major ARGB [pixels] array. A row/column counts as "border" when (nearly)
 * every sampled pixel is within [tolerance] of the corner colour. Returns
 * `[left, top, right, bottom]` (right/bottom exclusive), or null when there's nothing worth
 * trimming (no uniform border, or cropping would remove almost everything).
 */
fun findContentBounds(pixels: IntArray, width: Int, height: Int, tolerance: Int = 24): IntArray? {
    if (width < 16 || height < 16 || pixels.size < width * height) return null
    val ref = pixels[0]
    // Only trim near-white or near-black margins — colour borders are usually art.
    val refLum = lum(ref)
    if (refLum in 40..215) return null

    fun near(c: Int) = abs(r(c) - r(ref)) <= tolerance && abs(g(c) - g(ref)) <= tolerance && abs(b(c) - b(ref)) <= tolerance

    // Allow ~1% noisy pixels (scan dust, jpeg ringing) per line.
    fun rowIsBorder(y: Int): Boolean {
        val step = (width / 200).coerceAtLeast(1)
        var bad = 0; var n = 0
        var x = 0
        while (x < width) { if (!near(pixels[y * width + x])) bad++; n++; x += step }
        return bad <= n / 100
    }
    fun colIsBorder(x: Int, top: Int, bottom: Int): Boolean {
        val step = ((bottom - top) / 200).coerceAtLeast(1)
        var bad = 0; var n = 0
        var y = top
        while (y < bottom) { if (!near(pixels[y * width + x])) bad++; n++; y += step }
        return bad <= n / 100
    }

    var top = 0
    while (top < height && rowIsBorder(top)) top++
    var bottom = height
    while (bottom > top && rowIsBorder(bottom - 1)) bottom--
    if (bottom - top < height / 4) return null
    var left = 0
    while (left < width && colIsBorder(left, top, bottom)) left++
    var right = width
    while (right > left && colIsBorder(right - 1, top, bottom)) right--
    if (right - left < width / 4) return null

    // Keep a small breathing margin so art doesn't kiss the screen edge.
    val pad = (minOf(width, height) * 0.01f).toInt()
    left = (left - pad).coerceAtLeast(0)
    top = (top - pad).coerceAtLeast(0)
    right = (right + pad).coerceAtMost(width)
    bottom = (bottom + pad).coerceAtMost(height)

    val trimmed = (width * height) - (right - left) * (bottom - top)
    if (trimmed < width * height * 0.02f) return null // <2% — not worth a re-layout
    return intArrayOf(left, top, right, bottom)
}

private fun r(c: Int) = (c shr 16) and 0xFF
private fun g(c: Int) = (c shr 8) and 0xFF
private fun b(c: Int) = c and 0xFF
private fun lum(c: Int) = (r(c) * 299 + g(c) * 587 + b(c) * 114) / 1000

/** Coil transformation that trims page margins using [findContentBounds]. */
class CropBordersTransformation : Transformation() {
    override val cacheKey: String = "koma.cropBorders.v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        val pixels = IntArray(w * h)
        input.getPixels(pixels, 0, w, 0, 0, w, h)
        val bounds = findContentBounds(pixels, w, h) ?: return input
        return Bitmap.createBitmap(input, bounds[0], bounds[1], bounds[2] - bounds[0], bounds[3] - bounds[1])
    }
}
