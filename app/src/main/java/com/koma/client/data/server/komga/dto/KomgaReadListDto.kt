package com.koma.client.data.server.komga.dto

import kotlinx.serialization.Serializable

@Serializable
data class KomgaReadListDto(
    val id: String,
    val name: String,
    val summary: String = "",
    val ordered: Boolean = true,
    val bookIds: List<String> = emptyList(),
)
