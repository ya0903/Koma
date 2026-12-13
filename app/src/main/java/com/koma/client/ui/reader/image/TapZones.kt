package com.koma.client.ui.reader.image

import com.koma.client.ui.reader.common.TapZoneLayout

enum class TapAction { PREV, NEXT, MENU }

/**
 * Resolves a tap at ([x], [y]) inside a [width]×[height] reader to an action.
 *
 * Zones are defined for left-to-right reading; [invertHorizontal] mirrors them left↔right
 * (used for RTL manga and for the user's "invert taps" option — both together cancel out).
 *
 * Layouts (thirds of the screen):
 * - L_SHAPE: top row + middle-left = PREV, bottom row + middle-right = NEXT, centre = MENU.
 * - KINDLE:  top third = MENU, below it left third = PREV, right two-thirds = NEXT.
 * - EDGE:    left/right thirds = NEXT, bottom-centre = PREV, rest = MENU (one-handed).
 * - LEFT_RIGHT: left third = PREV, right third = NEXT, middle = MENU.
 * - DISABLED: everything opens the menu.
 */
fun tapActionAt(
    layout: TapZoneLayout,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    invertHorizontal: Boolean = false,
): TapAction {
    if (width <= 0f || height <= 0f) return TapAction.MENU
    val fx = (x / width).coerceIn(0f, 1f).let { if (invertHorizontal) 1f - it else it }
    val fy = (y / height).coerceIn(0f, 1f)
    val col = when { fx < 1f / 3f -> 0; fx < 2f / 3f -> 1; else -> 2 }
    val row = when { fy < 1f / 3f -> 0; fy < 2f / 3f -> 1; else -> 2 }

    val action = when (layout) {
        TapZoneLayout.L_SHAPE -> when {
            row == 0 -> TapAction.PREV
            row == 2 -> TapAction.NEXT
            col == 0 -> TapAction.PREV
            col == 2 -> TapAction.NEXT
            else -> TapAction.MENU
        }
        TapZoneLayout.KINDLE -> when {
            row == 0 -> TapAction.MENU
            col == 0 -> TapAction.PREV
            else -> TapAction.NEXT
        }
        TapZoneLayout.EDGE -> when {
            col != 1 -> TapAction.NEXT
            row == 2 -> TapAction.PREV
            else -> TapAction.MENU
        }
        TapZoneLayout.LEFT_RIGHT -> when (col) {
            0 -> TapAction.PREV
            2 -> TapAction.NEXT
            else -> TapAction.MENU
        }
        TapZoneLayout.DISABLED -> TapAction.MENU
    }
    return action
}

/** Grid (3×3, row-major) of actions — used to paint the tap-zone hint overlay. */
fun tapZoneGrid(layout: TapZoneLayout, invertHorizontal: Boolean): List<TapAction> =
    (0 until 9).map { i ->
        val r = i / 3
        val c = i % 3
        tapActionAt(layout, (c + 0.5f) / 3f, (r + 0.5f) / 3f, 1f, 1f, invertHorizontal)
    }
