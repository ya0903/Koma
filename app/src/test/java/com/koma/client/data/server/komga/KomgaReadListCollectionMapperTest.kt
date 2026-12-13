package com.koma.client.data.server.komga

import com.google.common.truth.Truth.assertThat
import com.koma.client.data.server.komga.dto.KomgaCollectionDto
import com.koma.client.data.server.komga.dto.KomgaReadListDto
import org.junit.Test

class KomgaReadListCollectionMapperTest {

    private val baseUrl = "https://komga.local/"
    private val serverId = "server1"

    @Test
    fun readList_maps_name_count_and_thumb() {
        val dto = KomgaReadListDto(
            id = "rl1",
            name = "Civil War",
            summary = "Marvel event",
            ordered = true,
            bookIds = listOf("b1", "b2", "b3"),
        )
        val result = dto.toDomain(serverId, baseUrl)
        assertThat(result.id).isEqualTo("rl1")
        assertThat(result.serverId).isEqualTo(serverId)
        assertThat(result.name).isEqualTo("Civil War")
        assertThat(result.summary).isEqualTo("Marvel event")
        assertThat(result.ordered).isTrue()
        assertThat(result.bookCount).isEqualTo(3)
        // Trailing slash in baseUrl must not double up.
        assertThat(result.thumbUrl).isEqualTo("https://komga.local/api/v1/readlists/rl1/thumbnail")
    }

    @Test
    fun collection_maps_name_count_and_thumb() {
        val dto = KomgaCollectionDto(
            id = "co1",
            name = "Golden Age",
            ordered = false,
            seriesIds = listOf("s1", "s2"),
        )
        val result = dto.toDomain(serverId, baseUrl)
        assertThat(result.id).isEqualTo("co1")
        assertThat(result.name).isEqualTo("Golden Age")
        assertThat(result.seriesCount).isEqualTo(2)
        assertThat(result.ordered).isFalse()
        assertThat(result.thumbUrl).isEqualTo("https://komga.local/api/v1/collections/co1/thumbnail")
    }
}
