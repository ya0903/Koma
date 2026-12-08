package com.koma.client.domain.model

/** A Komga collection: a named group of series. */
data class Collection(
    val id: String,
    val serverId: String,
    val name: String,
    val seriesCount: Int = 0,
    val ordered: Boolean = false,
    val thumbUrl: String? = null,
)
