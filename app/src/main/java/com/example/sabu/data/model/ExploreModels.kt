package com.example.sabu.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ExternalBook(
    val id: String,
    val title: String,
    val author: String? = null,
    @SerialName("source_name") val sourceName: String,
    val format: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    @SerialName("cover_color") val coverColor: String? = null,
    @SerialName("library_book_id") val libraryBookId: Long? = null,
    @SerialName("category_ids") val categoryIds: List<Long> = emptyList(),
) {
    val isInLibrary: Boolean get() = libraryBookId != null
}

@Serializable
data class ExploreSection(
    val id: String,
    val title: String,
    val books: List<ExternalBook> = emptyList(),
)

@Serializable
data class AddExternalBookRequest(
    @SerialName("external_id") val externalId: String,
    @SerialName("category_ids") val categoryIds: List<Long>,
)
