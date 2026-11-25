package com.patulod.core.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.PartMap

/** Patulod API v1, as the mobile apps use it: Bearer-token routes only. */
interface PatulodApi {

    /** Emails a six-digit code. Works the same for new and existing addresses. */
    @POST("auth/email-code")
    suspend fun requestCode(@Body body: EmailCodeRequest)

    /** Trades the code for a token; creates the customer account the first time. */
    @POST("auth/verify")
    suspend fun verify(@Body body: VerifyCodeRequest): SignInResponse

    /** Revokes the token the request carries. */
    @POST("auth/logout")
    suspend fun logout()

    @GET("me")
    suspend fun me(): UserDto

    @PATCH("me")
    suspend fun updateProfile(@Body body: ProfileUpdate): UserDto

    /** 204, so a null body, when the account has never applied to ride. */
    @GET("rider/application")
    suspend fun riderApplication(): Response<RiderApplicationDto>

    /** Text fields by name, and the three photos: license_photo, orcr_photo, selfie. */
    @Multipart
    @POST("rider/application")
    suspend fun submitRiderApplication(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part photos: List<MultipartBody.Part>,
    ): RiderApplicationDto

    /** Approved riders only; anyone else gets a 403. */
    @PUT("rider/availability")
    suspend fun setAvailability(@Body body: AvailabilityRequest): AvailabilityResponse
}
