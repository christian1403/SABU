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

interface SabuApiService {

    @GET("health")
    suspend fun health(): Response<ApiEnvelope<JsonObject>>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiEnvelope<AuthData>>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiEnvelope<AuthData>>

    @POST("auth/logout")
    suspend fun logout(@Body body: LogoutRequest): Response<ApiEnvelope<JsonObject>>

    @GET("auth/me")
    suspend fun me(): Response<ApiEnvelope<MeData>>

    @POST("fcm/token")
    suspend fun saveFcmToken(@Body body: FcmTokenRequest): Response<ApiEnvelope<JsonObject>>

    @GET("ebooks")
    suspend fun getEbooks(
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 100,
    ): Response<ApiEnvelope<List<EbookDto>>>

    @Multipart
    @POST("ebooks")
    suspend fun uploadEbook(
        @Part file: MultipartBody.Part,
        @Part("judul") judul: RequestBody,
        @Part("penulis") penulis: RequestBody?,
        @Part sampul: MultipartBody.Part? = null,
    ): Response<ApiEnvelope<EbookDto>>

    @DELETE("ebooks/{id}")
    suspend fun deleteEbook(@Path("id") id: Long): Response<ApiEnvelope<JsonObject>>

    @GET("explore/sections")
    suspend fun getExploreSections(): Response<DataResponse<List<ExploreSection>>>

    @GET("explore/sections/{id}")
    suspend fun getExploreSectionBooks(@Path("id") sectionId: String): Response<DataResponse<List<ExternalBook>>>

    @GET("explore/search")
    suspend fun searchExternalBooks(@Query("q") query: String): Response<DataResponse<List<ExternalBook>>>

    @POST("books/external")
    suspend fun addExternalBook(@Body body: AddExternalBookRequest): Response<DataResponse<Book>>
}
