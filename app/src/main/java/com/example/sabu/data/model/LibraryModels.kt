package com.example.sabu.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class BookSource {
    @SerialName("local") LOCAL,

    @SerialName("external") EXTERNAL,
}

@Serializable
data class Book(
    val id: Long,
    val title: String,
    val author: String? = null,
    val source: BookSource = BookSource.LOCAL,
    @SerialName("cover_url") val coverUrl: String? = null,
    @SerialName("cover_color") val coverColor: String? = null,
    @SerialName("category_ids") val categoryIds: List<Long> = emptyList(),
    @SerialName("last_read_at") val lastReadAt: String? = null,
    val format: String? = null,
    @SerialName("created_at") val addedAt: String? = null,
    @SerialName("external_id") val externalId: String? = null,
)

@Serializable
data class Category(
    val id: Long,
    val name: String,
    @SerialName("books_count") val booksCount: Int = 0,
)

@Serializable
data class CreateCategoryRequest(val name: String)

@Serializable
data class DataResponse<T>(val data: T)
