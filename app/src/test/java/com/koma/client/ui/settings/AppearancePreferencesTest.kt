package com.koma.client.ui.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppearancePreferencesTest {
    @Test
    fun default_when_unset() {
        val d = AppearancePreferences.decodeSections(null)
        assertThat(d.map { it.section }).isEqualTo(HomeSection.DEFAULT_ORDER)
        assertThat(d.all { it.visible }).isTrue()
    }

    @Test
    fun round_trips_order_and_visibility() {
        val cfg = listOf(
            HomeSectionConfig(HomeSection.RECENTLY_READ, false),
            HomeSectionConfig(HomeSection.KEEP_READING, true),
        ) + HomeSection.entries.filter { it != HomeSection.RECENTLY_READ && it != HomeSection.KEEP_READING }
            .map { HomeSectionConfig(it, true) }
        val decoded = AppearancePreferences.decodeSections(AppearancePreferences.encodeSections(cfg))
        assertThat(decoded).isEqualTo(cfg)
    }

    @Test
    fun drops_unknown_and_appends_new_sections() {
        val decoded = AppearancePreferences.decodeSections("ON_DECK:0,BOGUS:1,ON_DECK:1")
        assertThat(decoded.first()).isEqualTo(HomeSectionConfig(HomeSection.ON_DECK, false))
        assertThat(decoded.map { it.section }.toSet()).isEqualTo(HomeSection.entries.toSet())
        assertThat(decoded).hasSize(HomeSection.entries.size)
    }
}
