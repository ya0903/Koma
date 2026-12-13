package com.koma.client.ui.reader.image

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Zoom/pan state for one reader page.
 *
 * Scale is clamped to [minScale]..[maxScale]; offset is clamped so the page never drifts
 * past its own edges. [isZoomed] lets the pager disable swiping while the user pans.
 */
@Stable
class ZoomState(
    val minScale: Float = 1f,
    val maxScale: Float = 5f,
    val doubleTapScale: Float = 2.5f,
) {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    internal var size: IntSize = IntSize.Zero

    val isZoomed: Boolean get() = scale > 1.01f

    private val anim = Animatable(1f)

    private fun clampOffset(o: Offset, s: Float): Offset {
        val maxX = (size.width * (s - 1f)) / 2f
        val maxY = (size.height * (s - 1f)) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    /** Applies a pinch: zoom by [zoom] around [centroid] (container coords) and translate by [pan]. */
    fun transform(zoom: Float, pan: Offset, centroid: Offset) {
        val newScale = (scale * zoom).coerceIn(minScale, maxScale)
        val center = Offset(size.width / 2f, size.height / 2f)
        // Keep the point under the fingers stationary while scaling.
        val focus = centroid - center
        val effectiveZoom = newScale / scale
        val newOffset = (offset - focus) * effectiveZoom + focus + pan
        scale = newScale
        offset = clampOffset(newOffset, newScale)
    }

    fun pan(delta: Offset) {
        offset = clampOffset(offset + delta, scale)
    }

    /** Webtoon variant: zoom about the horizontal centroid only; vertical stays with the list. */
    fun transformHorizontal(zoom: Float, panX: Float, centroidX: Float) {
        val newScale = (scale * zoom).coerceIn(minScale, maxScale)
        val focus = centroidX - size.width / 2f
        val effectiveZoom = newScale / scale
        val newX = (offset.x - focus) * effectiveZoom + focus + panX
        scale = newScale
        offset = clampOffset(Offset(newX, 0f), newScale).copy(y = 0f)
    }

    fun panHorizontal(dx: Float) {
        offset = clampOffset(Offset(offset.x + dx, 0f), scale).copy(y = 0f)
    }

    suspend fun animateTo(targetScale: Float, focus: Offset? = null) {
        val startScale = scale
        val startOffset = offset
        val center = Offset(size.width / 2f, size.height / 2f)
        val targetOffset = if (focus == null || targetScale <= 1f) Offset.Zero
        else clampOffset((center - focus) * (targetScale - 1f), targetScale)
        anim.snapTo(0f)
        anim.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 500f)) {
            val t = value
            scale = startScale + (targetScale - startScale) * t
            offset = startOffset + (targetOffset - startOffset) * t
        }
    }

    suspend fun reset() = animateTo(1f)

    fun snapReset() {
        scale = 1f
        offset = Offset.Zero
    }
}

@Composable
fun rememberZoomState(): ZoomState = remember { ZoomState() }

/**
 * Pinch-to-zoom, pan-when-zoomed and (optionally) double-tap-to-zoom, plus single-tap
 * reporting for tap zones.
 *
 * At scale 1 single-finger drags are NOT consumed, so a parent pager keeps swiping pages.
 * Two-finger gestures and any drag while zoomed are consumed.
 */
fun Modifier.zoomable(
    state: ZoomState,
    scope: CoroutineScope,
    doubleTapEnabled: Boolean,
    onTap: (Offset, IntSize) -> Unit,
): Modifier = this
    .onSizeChanged { state.size = it }
    .pointerInput(state, doubleTapEnabled) {
        detectTapGestures(
            onTap = { onTap(it, size) },
            onDoubleTap = if (doubleTapEnabled) {
                { pos ->
                    scope.launch {
                        if (state.isZoomed) state.reset() else state.animateTo(state.doubleTapScale, pos)
                    }
                }
            } else null,
        )
    }
    .pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pointers = event.changes.count { it.pressed }
                if (pointers >= 2) {
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    val centroid = event.calculateCentroid(useCurrent = true)
                    if (zoom != 1f || pan != Offset.Zero) {
                        state.transform(zoom, pan, centroid)
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                } else if (pointers == 1 && state.isZoomed) {
                    val pan = event.calculatePan()
                    if (pan != Offset.Zero) {
                        state.pan(pan)
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
            if (state.scale < 1.02f) state.snapReset()
        }
    }
    .graphicsLayer {
        scaleX = state.scale
        scaleY = state.scale
        translationX = state.offset.x
        translationY = state.offset.y
    }


/**
 * Zoom for the webtoon strip: pinch scales the whole strip, one-finger drags pan sideways
 * when zoomed but are NOT consumed, so the list keeps scrolling vertically.
 * Scale is applied around the top-centre so vertical position isn't distorted.
 */
fun Modifier.webtoonZoomable(
    state: ZoomState,
    scope: CoroutineScope,
    doubleTapEnabled: Boolean,
    onTap: (Offset, IntSize) -> Unit,
): Modifier = this
    .onSizeChanged { state.size = it }
    .pointerInput(state, doubleTapEnabled) {
        detectTapGestures(
            onTap = { onTap(it, size) },
            onDoubleTap = if (doubleTapEnabled) {
                { pos ->
                    scope.launch {
                        if (state.isZoomed) state.reset() else state.animateTo(2f, Offset(pos.x, size.height / 2f))
                    }
                }
            } else null,
        )
    }
    .pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pointers = event.changes.count { it.pressed }
                if (pointers >= 2) {
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    val centroid = event.calculateCentroid(useCurrent = true)
                    state.transformHorizontal(zoom, pan.x, centroid.x)
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                } else if (pointers == 1 && state.isZoomed) {
                    state.panHorizontal(event.calculatePan().x)
                }
            } while (event.changes.any { it.pressed })
            if (state.scale < 1.02f) state.snapReset()
        }
    }
    .graphicsLayer {
        scaleX = state.scale
        scaleY = state.scale
        translationX = state.offset.x
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
    }
