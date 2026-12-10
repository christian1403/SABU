package com.example.sabu.data.remote

import com.example.sabu.data.model.AddExternalBookRequest
import com.example.sabu.data.model.ApiEnvelope
import com.example.sabu.data.model.AuthData
import com.example.sabu.data.model.FcmTokenRequest
import com.example.sabu.data.model.EbookDto
import com.example.sabu.data.model.LogoutRequest
import com.example.sabu.data.model.MeData
import kotlinx.serialization.json.JsonObject
import com.example.sabu.data.model.ExploreSection
import com.example.sabu.data.model.ExternalBook
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.DataResponse
import com.example.sabu.data.model.LoginRequest
import com.example.sabu.data.model.RegisterRequest
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoint API Laravel (base URL `.../api/v1/`, lihat [ApiClient]).
 * Rute yang perlu login memakai header `Authorization: Bearer <token>`,
 * yang ditambahkan otomatis oleh interceptor di [ApiClient].
 *
 * Auth, Pustaka, dan Impor sudah sesuai API SABU v1 (Postman collection). Endpoint Jelajah masih
 * rancangan dari app dan baru dipakai saat `USE_DUMMY_EXPLORE = false`.
 */
interface SabuApiService {

    // ---------- Auth (API SABU v1) ----------

    @GET("health")
    suspend fun health(): Response<ApiEnvelope<JsonObject>>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiEnvelope<AuthData>>

    /** Membuat akun lalu langsung mengembalikan token (user otomatis masuk). */
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiEnvelope<AuthData>>

    @POST("auth/logout")
    suspend fun logout(@Body body: LogoutRequest): Response<ApiEnvelope<JsonObject>>

    @GET("auth/me")
    suspend fun me(): Response<ApiEnvelope<MeData>>

    // ---------- Push notification (API SABU v1, perlu token) ----------

    /** Simpan / perbarui token FCM perangkat ini. */
    @POST("fcm/token")
    suspend fun saveFcmToken(@Body body: FcmTokenRequest): Response<ApiEnvelope<JsonObject>>

    // ---------- Pustaka & Impor: ebook (API SABU v1, perlu token) ----------

    /**
     * Ebook yang boleh dilihat user: miliknya sendiri + katalog eksternal (admin: semua).
     * Urut dari ID terbaru, terpaginasi (`meta.last_page`).
     * @param query cari di judul & penulis; null = semua.
     */
    @GET("ebooks")
    suspend fun getEbooks(
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 100,
    ): Response<ApiEnvelope<List<EbookDto>>>

    /**
     * Unggah satu file PDF/EPUB (multipart). Sukses: 201 `{"data": {...ebook}}`.
     * Server mengecek isi file: bukan PDF/EPUB valid → 415; terlalu besar → 413 / 422 `errors.file`.
     */
    @Multipart
    @POST("ebooks")
    suspend fun uploadEbook(
        @Part file: MultipartBody.Part,
        @Part("judul") judul: RequestBody,
        @Part("penulis") penulis: RequestBody?,
    ): Response<ApiEnvelope<EbookDto>>

    /** Hapus ebook milik user (file & sampul ikut dihapus di server). */
    @DELETE("ebooks/{id}")
    suspend fun deleteEbook(@Path("id") id: Long): Response<ApiEnvelope<JsonObject>>

    // ---------- Jelajah (perlu token) ----------

    /** Rak rekomendasi di beranda Jelajah. */
    @GET("explore/sections")
    suspend fun getExploreSections(): Response<DataResponse<List<ExploreSection>>>

    /** Semua buku dalam satu rak ("Lihat semua"). */
    @GET("explore/sections/{id}")
    suspend fun getExploreSectionBooks(@Path("id") sectionId: String): Response<DataResponse<List<ExternalBook>>>

    /** Cari ebook di sumber eksternal (judul atau penulis). */
    @GET("explore/search")
    suspend fun searchExternalBooks(@Query("q") query: String): Response<DataResponse<List<ExternalBook>>>

    /** Tambahkan buku eksternal ke Pustaka, atau ganti kategorinya bila sudah ada. 201 = baru, 200 = diperbarui. */
    @POST("books/external")
    suspend fun addExternalBook(@Body body: AddExternalBookRequest): Response<DataResponse<Book>>
}
