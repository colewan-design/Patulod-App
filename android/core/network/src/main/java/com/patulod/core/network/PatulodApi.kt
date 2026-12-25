package com.patulod.core.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

/** Komyuter API v1, as the mobile apps use it: Bearer-token routes only. */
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

    /** Deletes the account for good. 204; 409 with the reason while an errand is under way. */
    @DELETE("me")
    suspend fun deleteAccount()

    /** Emails a code to the address the account should move to. 409 for accounts whose address is fixed. */
    @POST("me/email-code")
    suspend fun requestEmailChange(@Body body: EmailCodeRequest)

    /** Trades that code for the move: the account signs in with the new address from then on. */
    @PUT("me/email")
    suspend fun changeEmail(@Body body: ChangeEmailRequest): UserDto

    /** A new profile photo (multipart `photo`). Answers with the account. */
    @Multipart
    @POST("me/avatar")
    suspend fun uploadAvatar(@Part photo: MultipartBody.Part): UserDto

    @DELETE("me/avatar")
    suspend fun deleteAvatar(): UserDto

    /** An image the API serves to this person, by its relative URL (a profile photo). */
    @Streaming
    @GET
    suspend fun image(@Url path: String): ResponseBody

    /** The customer's saved places, oldest first. */
    @GET("me/places")
    suspend fun savedPlaces(): List<SavedPlaceDto>

    @POST("me/places")
    suspend fun addSavedPlace(@Body body: NewSavedPlace): SavedPlaceDto

    /** 204. */
    @DELETE("me/places/{id}")
    suspend fun deleteSavedPlace(@Path("id") id: Long): Response<Unit>

    /** People this person blocked, latest first. */
    @GET("me/blocks")
    suspend fun blocks(): List<BlockDto>

    /** 204. */
    @DELETE("me/blocks/{user}")
    suspend fun unblock(@Path("user") userId: Long)

    /** One app's in-app history, newest first: [app] is "customer" or "rider". */
    @GET("notifications")
    suspend fun notifications(@Query("app") app: String): NoticesDto

    @GET("notifications/unread")
    suspend fun unreadNotifications(@Query("app") app: String): UnreadNoticesDto

    /** Marks that app's history read. 204. */
    @POST("notifications/read")
    suspend fun readNotifications(@Body body: NoticeApp): Response<Unit>

    /** 204, so a null body, when the account has never applied to ride. */
    @GET("rider/application")
    suspend fun riderApplication(): Response<RiderApplicationDto>

    /** Text fields by name, and the photos: license_photo, orcr_photo, selfie and, for someone else's motorcycle, owner_authorization. */
    @Multipart
    @POST("rider/application")
    suspend fun submitRiderApplication(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part photos: List<MultipartBody.Part>,
    ): RiderApplicationDto

    /** Approved riders only; anyone else gets a 403. */
    @PUT("rider/availability")
    suspend fun setAvailability(@Body body: AvailabilityRequest): AvailabilityResponse

    /** A renewed license for an administrator to check. Approved riders only. */
    @Multipart
    @POST("rider/license")
    suspend fun renewLicense(@Part("license_expires_on") expiresOn: RequestBody, @Part photo: MultipartBody.Part): UserDto

    /** The motorcycle's make, model, year and colour. Approved riders only. */
    @PUT("rider/vehicle")
    suspend fun setVehicle(@Body body: VehicleRequest): VehicleDto

    /** Where to connect for live updates; 204 (a null body) when the server doesn't broadcast. */
    @GET("realtime")
    suspend fun realtime(): Response<RealtimeDto>

    /** Signs a Reverb private-channel subscription. The body is the JSON the socket client wants. */
    @FormUrlEncoded
    @POST("broadcasting/auth")
    suspend fun authorizeChannel(@Field("socket_id") socketId: String, @Field("channel_name") channelName: String): ResponseBody

    /** Registers this phone for push notifications, or moves its token to this account. */
    @PUT("devices/push-token")
    suspend fun registerPushToken(@Body body: PushToken)

    /** The areas Komyuter serves. Public. */
    @GET("service-areas")
    suspend fun serviceAreas(): List<ServiceAreaDto>

    /** The fee suggestion's rates and the item limits. Public. */
    @GET("errand-rules")
    suspend fun errandRules(): ErrandRulesDto

    /** Someone picked a place outside every area. The API keeps a count for the town, nothing else. */
    @POST("outside-areas")
    suspend fun countOutside(@Body body: PinDto): Response<Unit>

    // The customer's errands.

    /** This account's own errands, newest first. */
    @GET("errands")
    suspend fun errands(): List<ErrandDto>

    /** [key] is the same for every retry of one post, so it is never posted twice. */
    @POST("errands")
    suspend fun postErrand(@Header("Idempotency-Key") key: String, @Body body: NewErrand): ErrandDto

    @GET("errands/{id}")
    suspend fun errand(@Path("id") id: Long): ErrandDto

    /** Offers still waiting on the customer's errand, cheapest first. */
    @GET("errands/{id}/offers")
    suspend fun offers(@Path("id") id: Long): List<OfferDto>

    @POST("errands/{id}/offers/{offer}/accept")
    suspend fun acceptOffer(@Path("id") id: Long, @Path("offer") offer: Long, @Body body: AcceptOffer): ErrandDto

    /** The customer confirms it's done, once the rider is on the last leg. */
    @POST("errands/{id}/confirm")
    suspend fun confirmErrand(@Path("id") id: Long): ErrandDto

    /** The customer, or the assigned rider, calls it off with a reason. */
    @POST("errands/{id}/cancel")
    suspend fun cancelErrand(@Path("id") id: Long, @Body body: CancelErrand): ErrandDto

    /** Rates the other side of a finished errand, once: 1–5 stars and an optional comment. */
    @POST("errands/{id}/review")
    suspend fun review(@Path("id") id: Long, @Body body: ReviewDto): ErrandDto

    /** Reports the other side to Komyuter's administrators. The reported person isn't told. */
    @POST("errands/{id}/report")
    suspend fun report(@Path("id") id: Long, @Body body: NewReport)

    /** Blocks the other side: the two aren't matched again. 204. */
    @POST("errands/{id}/block")
    suspend fun block(@Path("id") id: Long, @Body body: NewBlock)

    /** The conversation, oldest first: all of it, or only what came [after] a message id. */
    @GET("errands/{id}/messages")
    suspend fun messages(@Path("id") id: Long, @Query("after") after: Long? = null): List<MessageDto>

    @POST("errands/{id}/messages")
    suspend fun sendMessage(@Path("id") id: Long, @Body body: NewMessage): MessageDto

    /** This person has seen the conversation up to a message id. 204. */
    @PUT("errands/{id}/messages/read")
    suspend fun markRead(@Path("id") id: Long, @Body body: ReadUpTo)

    /**
     * Adds a photo: [kind] is "reference" (the customer, while it is open), or
     * "pickup" or "completion" (the assigned rider). Answers with the errand.
     */
    @Multipart
    @POST("errands/{id}/photos")
    suspend fun addPhoto(@Path("id") id: Long, @Part("kind") kind: RequestBody, @Part photo: MultipartBody.Part): ErrandDto

    /** The image itself: JPEG, PNG or WebP bytes. */
    @Streaming
    @GET("errands/{id}/photos/{photo}")
    suspend fun photo(@Path("id") id: Long, @Path("photo") photo: Long): ResponseBody

    /** The customer removes one of their reference photos while the errand is open. */
    @DELETE("errands/{id}/photos/{photo}")
    suspend fun deletePhoto(@Path("id") id: Long, @Path("photo") photo: Long): ErrandDto

    /** A rider who offered on, or is carrying, one of this customer's errands. 404 for anyone else. */
    @GET("riders/{id}")
    suspend fun riderProfile(@Path("id") id: Long): RiderProfileDto

    // Riders (approved only).

    /** Open errands, newest first. [category] is a wire name; [area] a service area's slug. */
    @GET("rider/feed")
    suspend fun feed(@Query("category") category: String? = null, @Query("area") area: String? = null): List<ErrandDto>

    /** This rider's offers, most recently changed first. */
    @GET("rider/offers")
    suspend fun myOffers(@Query("status") status: String? = null): List<OfferDto>

    /** Sends an offer, or changes a pending one. */
    @PUT("rider/errands/{id}/offer")
    suspend fun sendOffer(@Path("id") id: Long, @Body body: OfferTerms): OfferDto

    @DELETE("rider/errands/{id}/offer")
    suspend fun withdrawOffer(@Path("id") id: Long): OfferDto

    /** Errands this rider was chosen for, most recently assigned first: the way back to old conversations. */
    @GET("rider/errands")
    suspend fun riderErrands(): List<ErrandDto>

    /** 204, so a null body, when the rider is carrying nothing. */
    @GET("rider/active")
    suspend fun activeErrand(): Response<ErrandDto>

    /** Moves the errand one step on; the wire name of the step it moves to. */
    @POST("rider/errands/{id}/status")
    suspend fun advance(@Path("id") id: Long, @Body body: ErrandStep): ErrandDto
}
