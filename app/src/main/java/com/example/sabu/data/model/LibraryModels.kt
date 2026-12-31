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
data class CategoryDto(
    val id: Long,
    val nama: String,
    @SerialName("books_count") val booksCount: Int = 0,
)

fun CategoryDto.toCategory(): Category = Category(id = id, name = nama, booksCount = booksCount)

@Serializable
data class LibraryItemDto(
    val ebook: EbookDto,
    val categories: List<CategoryDto> = emptyList(),
    @SerialName("last_read_at") val lastReadAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

fun LibraryItemDto.toBook(): Book =
    ebook.toBook(categories.map { it.id }).copy(lastReadAt = lastReadAt, addedAt = createdAt ?: ebook.createdAt)

@Serializable
data class CreateCategoryRequest(val nama: String)

@Serializable
data class SetCategoriesRequest(@SerialName("category_ids") val categoryIds: List<Long>)

@Serializable
data class DataResponse<T>(val data: T)
