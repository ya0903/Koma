package com.koma.client.domain.model

/** A Komga read list: an (optionally ordered) list of books, often a cross-series reading order. */
data class ReadList(
    val id: String,
    val serverId: String,
    val name: String,
    val summary: String = "",
    val bookCount: Int = 0,
    val ordered: Boolean = true,
    val thumbUrl: String? = null,
)
