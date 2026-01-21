package com.nedhuo.customtv.data.remote

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Video parsing API service interface
 */
interface VideoApiService {

    @GET
    suspend fun getPage(@Url url: String): String

    @POST
    suspend fun postForm(
        @Url url: String,
        @Header("Content-Type") contentType: String = "application/x-www-form-urlencoded",
        @retrofit2.http.FieldMap fields: Map<String, String>
    ): String
}

/**
 * API response wrapper for parsed results
 */
data class ApiResponse<T>(
    val success: Boolean,
    val data: T?,
    val message: String?,
    val errorCode: Int? = null
)
