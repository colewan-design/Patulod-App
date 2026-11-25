package com.patulod.core.auth

import android.content.Context
import android.os.Build
import com.patulod.core.network.ApiException
import com.patulod.core.network.EmailCodeRequest
import com.patulod.core.network.PatulodApi
import com.patulod.core.network.PatulodApiFactory
import com.patulod.core.network.ProfileUpdate
import com.patulod.core.network.UserDto
import com.patulod.core.network.VerifyCodeRequest
import com.patulod.core.network.apiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the person stands with the API. Each app draws one screen per state. */
sealed interface SessionState {
    /** A saved sign-in is being checked with the server. */
    data object Checking : SessionState

    /** A saved sign-in couldn't be checked: no connection. */
    data class Unreachable(val message: String) : SessionState

    data object SignedOut : SessionState

    /** Signed in. The account may still need its profile finished. */
    data class SignedIn(val user: UserDto) : SessionState
}

/**
 * The one session an app process has: the API client, the token behind it,
 * and the signed-in account. Create it once, in the Application.
 */
class Session(context: Context, baseUrl: String, appLabel: String) {

    private val tokens = TokenStore(context.applicationContext)

    @Volatile
    private var token: String? = tokens.read()

    val api: PatulodApi = PatulodApiFactory.create(
        baseUrl = baseUrl,
        userAgent = "$appLabel/Android-${Build.VERSION.RELEASE}",
        token = { token },
        onUnauthorized = ::forget,
    )

    private val _state = MutableStateFlow(if (token == null) SessionState.SignedOut else SessionState.Checking)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    /** Re-reads the account. Offline, it keeps what is on screen unless nothing is known yet. */
    suspend fun refresh() {
        if (token == null) {
            _state.value = SessionState.SignedOut
            return
        }
        try {
            _state.value = SessionState.SignedIn(apiCall { api.me() })
        } catch (e: ApiException) {
            when {
                e.status == 401 -> forget()
                _state.value !is SessionState.SignedIn -> _state.value = SessionState.Unreachable(e.message)
            }
        }
    }

    /** Emails a sign-in code. The same step signs up an address Patulod hasn't seen. */
    suspend fun requestCode(email: String) {
        apiCall { api.requestCode(EmailCodeRequest(email.trim())) }
    }

    suspend fun verify(email: String, code: String) {
        val response = apiCall { api.verify(VerifyCodeRequest(email.trim(), code.trim(), deviceName())) }
        token = response.token
        tokens.write(response.token)
        _state.value = SessionState.SignedIn(response.user)
    }

    /** Name, mobile number and, the first time, consent to the terms and privacy notice. */
    suspend fun completeProfile(name: String, mobile: String, consent: Boolean) {
        val user = apiCall { api.updateProfile(ProfileUpdate(name.trim(), mobile.trim(), consent.takeIf { it })) }
        _state.value = SessionState.SignedIn(user)
    }

    /** Signs out here even when the server can't be told; the token then expires on its own. */
    suspend fun signOut() {
        try {
            apiCall { api.logout() }
        } catch (_: ApiException) {
        }
        forget()
    }

    private fun forget() {
        token = null
        tokens.clear()
        _state.value = SessionState.SignedOut
    }

    private fun deviceName(): String = "${Build.MANUFACTURER} ${Build.MODEL}".take(100)
}
