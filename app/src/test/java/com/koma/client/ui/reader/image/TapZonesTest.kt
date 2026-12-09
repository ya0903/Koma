package com.koma.client.ui.reader.image

import com.google.common.truth.Truth.assertThat
import com.koma.client.ui.reader.common.TapZoneLayout
import org.junit.Test

class TapZonesTest {
    private fun at(layout: TapZoneLayout, fx: Float, fy: Float, invert: Boolean = false) =
        tapActionAt(layout, fx * 900f, fy * 1800f, 900f, 1800f, invert)

    @Test
    fun lShape_regions() {
        assertThat(at(TapZoneLayout.L_SHAPE, 0.5f, 0.1f)).isEqualTo(TapAction.PREV) // top row
        assertThat(at(TapZoneLayout.L_SHAPE, 0.1f, 0.5f)).isEqualTo(TapAction.PREV) // middle-left
        assertThat(at(TapZoneLayout.L_SHAPE, 0.5f, 0.5f)).isEqualTo(TapAction.MENU) // centre
        assertThat(at(TapZoneLayout.L_SHAPE, 0.9f, 0.5f)).isEqualTo(TapAction.NEXT) // middle-right
        assertThat(at(TapZoneLayout.L_SHAPE, 0.5f, 0.9f)).isEqualTo(TapAction.NEXT) // bottom row
    }

    @Test
    fun invert_mirrors_horizontally_for_rtl() {
        assertThat(at(TapZoneLayout.LEFT_RIGHT, 0.1f, 0.5f, invert = true)).isEqualTo(TapAction.NEXT)
        assertThat(at(TapZoneLayout.LEFT_RIGHT, 0.9f, 0.5f, invert = true)).isEqualTo(TapAction.PREV)
        // Vertical bands of L-shape are unaffected by horizontal mirroring.
        assertThat(at(TapZoneLayout.L_SHAPE, 0.5f, 0.1f, invert = true)).isEqualTo(TapAction.PREV)
    }

    @Test
    fun kindle_top_is_menu_and_right_two_thirds_next() {
        assertThat(at(TapZoneLayout.KINDLE, 0.9f, 0.1f)).isEqualTo(TapAction.MENU)
        assertThat(at(TapZoneLayout.KINDLE, 0.1f, 0.6f)).isEqualTo(TapAction.PREV)
        assertThat(at(TapZoneLayout.KINDLE, 0.5f, 0.6f)).isEqualTo(TapAction.NEXT)
    }

    @Test
    fun edge_sides_are_next_bottom_centre_prev() {
        assertThat(at(TapZoneLayout.EDGE, 0.05f, 0.5f)).isEqualTo(TapAction.NEXT)
        assertThat(at(TapZoneLayout.EDGE, 0.95f, 0.5f)).isEqualTo(TapAction.NEXT)
        assertThat(at(TapZoneLayout.EDGE, 0.5f, 0.9f)).isEqualTo(TapAction.PREV)
        assertThat(at(TapZoneLayout.EDGE, 0.5f, 0.3f)).isEqualTo(TapAction.MENU)
    }

    @Test
    fun disabled_and_degenerate_sizes_open_menu() {
        assertThat(at(TapZoneLayout.DISABLED, 0.9f, 0.9f)).isEqualTo(TapAction.MENU)
        assertThat(tapActionAt(TapZoneLayout.L_SHAPE, 1f, 1f, 0f, 0f)).isEqualTo(TapAction.MENU)
    }

    @Test
    fun grid_matches_point_lookup() {
        val grid = tapZoneGrid(TapZoneLayout.L_SHAPE, invertHorizontal = false)
        assertThat(grid).hasSize(9)
        assertThat(grid[4]).isEqualTo(TapAction.MENU)
        assertThat(grid[0]).isEqualTo(TapAction.PREV)
        assertThat(grid[8]).isEqualTo(TapAction.NEXT)
    }
}
