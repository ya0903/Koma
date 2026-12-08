package com.koma.client.ui.reader.image

import com.google.common.truth.Truth.assertThat
import com.koma.client.ui.reader.common.ReadingDirection
import org.junit.Test

class ReadingDirectionMetadataTest {
    @Test
    fun maps_komga_values() {
        assertThat(readingDirectionFromMetadata("RIGHT_TO_LEFT")).isEqualTo(ReadingDirection.RTL)
        assertThat(readingDirectionFromMetadata("LEFT_TO_RIGHT")).isEqualTo(ReadingDirection.LTR)
        assertThat(readingDirectionFromMetadata("WEBTOON")).isEqualTo(ReadingDirection.WEBTOON)
        assertThat(readingDirectionFromMetadata("vertical")).isEqualTo(ReadingDirection.VERTICAL)
        assertThat(readingDirectionFromMetadata("")).isNull()
        assertThat(readingDirectionFromMetadata(null)).isNull()
    }

    @Test
    fun komga_thumbnail_url_only_for_komga_pages() {
        assertThat(thumbnailUrlFor("https://h/api/v1/books/ABC/pages/3")).isEqualTo("https://h/api/v1/books/ABC/pages/3/thumbnail")
        assertThat(thumbnailUrlFor("file:///data/x/003.jpg")).isEqualTo("file:///data/x/003.jpg")
    }
}
