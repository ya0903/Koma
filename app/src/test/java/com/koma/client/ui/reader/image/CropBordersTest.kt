package com.koma.client.ui.reader.image

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CropBordersTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val ink = 0xFF333333.toInt()

    /** w×h canvas of [bg] with an [ink] block covering [l,t)-[r,b). */
    private fun page(w: Int, h: Int, bg: Int, l: Int, t: Int, r: Int, b: Int): IntArray =
        IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            if (x in l until r && y in t until b) ink else bg
        }

    @Test
    fun trims_white_margins_with_small_padding() {
        val bounds = findContentBounds(page(200, 300, white, 30, 40, 170, 260), 200, 300)!!
        // 1% padding of min(200,300) = 2px
        assertThat(bounds.toList()).containsExactly(28, 38, 172, 262).inOrder()
    }

    @Test
    fun trims_black_margins() {
        val bounds = findContentBounds(page(200, 300, black, 20, 20, 180, 280), 200, 300)
        assertThat(bounds).isNotNull()
    }

    @Test
    fun leaves_full_bleed_art_alone() {
        // Corner pixel is mid-grey "art", not a paper margin.
        assertThat(findContentBounds(IntArray(200 * 300) { ink }, 200, 300)).isNull()
    }

    @Test
    fun ignores_tiny_trims_and_blank_pages() {
        assertThat(findContentBounds(page(200, 300, white, 1, 1, 199, 299), 200, 300)).isNull()
        assertThat(findContentBounds(IntArray(200 * 300) { white }, 200, 300)).isNull()
    }
}
