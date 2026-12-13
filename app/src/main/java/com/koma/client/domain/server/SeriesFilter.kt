package com.koma.client.domain.server

data class SeriesFilter(
    val readStatus: ReadStatus = ReadStatus.ALL,
    val sortBy: SeriesSort = SeriesSort.TITLE,
    val genre: String? = null,
    val publisher: String? = null,
) {
    enum class ReadStatus { ALL, UNREAD, IN_PROGRESS, COMPLETED }

    /** True when any genre/publisher facet is applied (read status/sort are always set). */
    val hasFacets: Boolean get() = genre != null || publisher != null
}

enum class SeriesSort(val label: String) {
    TITLE("Title A–Z"),
    TITLE_DESC("Title Z–A"),
    DATE_ADDED("Date added"),
    DATE_UPDATED("Recently updated"),
    RELEASE_DATE("Release date"),
    LAST_READ("Last read"),
}
