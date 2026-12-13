package com.koma.client.ui.reader.image

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SpreadsTest {
    @Test
    fun single_mode_is_one_page_each() {
        assertThat(buildSpreads(3, double = false)).containsExactly(listOf(0), listOf(1), listOf(2)).inOrder()
    }

    @Test
    fun double_mode_keeps_cover_alone_then_pairs() {
        assertThat(buildSpreads(6, double = true))
            .containsExactly(listOf(0), listOf(1, 2), listOf(3, 4), listOf(5)).inOrder()
    }

    @Test
    fun wide_pages_stand_alone_and_restart_pairing() {
        assertThat(buildSpreads(7, double = true, widePages = setOf(3)))
            .containsExactly(listOf(0), listOf(1, 2), listOf(3), listOf(4, 5), listOf(6)).inOrder()
    }

    @Test
    fun spreadIndexOf_finds_containing_spread() {
        val spreads = buildSpreads(6, double = true)
        assertThat(spreadIndexOf(spreads, 0)).isEqualTo(0)
        assertThat(spreadIndexOf(spreads, 2)).isEqualTo(1)
        assertThat(spreadIndexOf(spreads, 5)).isEqualTo(3)
        assertThat(spreadIndexOf(spreads, 99)).isEqualTo(0)
    }

    @Test
    fun empty_book() {
        assertThat(buildSpreads(0, double = true)).isEmpty()
    }
}
