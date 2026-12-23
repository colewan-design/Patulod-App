package com.patulod.core.network

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.create
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * A failed API call, with a [message] written to show the person as it is
 * and, on a 422, the [fieldErrors] by field name. [status] is 0 when the
 * server could not be reached at all.
 */
class ApiException(
    val status: Int,
    override val message: String,
    val fieldErrors: Map<String, String> = emptyMap(),
) : Exception(message) {
    val unreachable: Boolean get() = status == 0
}

object PatulodApiFactory {

    internal val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    /**
     * [token] is read on every request. [onUnauthorized] runs when the API
     * refuses a token it once accepted (expired or revoked), so the app can
     * send the person back to sign in.
     */
    fun create(
        baseUrl: String,
        userAgent: String,
        token: () -> String?,
        onUnauthorized: () -> Unit,
    ): PatulodApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            // Three photos go up in one request on mobile data.
            .writeTimeout(90, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val sent = token()
                val request = chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .header("User-Agent", userAgent)
                    .apply { if (sent != null) header("Authorization", "Bearer $sent") }
                    .build()
                chain.proceed(request).also { response ->
                    if (response.code == 401 && sent != null) onUnauthorized()
                }
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create()
    }
}

/** Runs one API call, turning HTTP and connection failures into [ApiException]. */
suspend fun <T> apiCall(block: suspend () -> T): T = try {
    // Retrofit throws for a failed call, except where the method returns a Response.
    block().also { if (it is Response<*> && !it.isSuccessful) throw HttpException(it) }
} catch (e: HttpException) {
    throw e.toApiException()
} catch (e: IOException) {
    throw ApiException(0, "Couldn't reach Komyuter. Check your connection and try again.")
} catch (_: SerializationException) {
    // Not our API's answer: a Wi-Fi sign-in page, or a server newer than this app.
    throw ApiException(0, "Couldn't read Komyuter's answer. Check your connection and try again.")
}

private fun HttpException.toApiException(): ApiException {
    val body = runCatching { response()?.errorBody()?.string() }.getOrNull()
    val parsed = body?.let { runCatching { PatulodApiFactory.json.decodeFromString<ErrorBody>(it) }.getOrNull() }
    val message = when (code()) {
        429 -> "Too many tries. Wait a minute and try again."
        in 500..599 -> "Komyuter is having trouble right now. Try again in a moment."
        else -> parsed?.message ?: "Something went wrong. Try again."
    }
    return ApiException(code(), message, parsed?.errors.orEmpty().mapValues { (_, messages) -> messages.first() })
}
