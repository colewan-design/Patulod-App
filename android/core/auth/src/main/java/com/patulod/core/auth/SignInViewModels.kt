package com.patulod.core.auth

import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.network.ApiException
import com.patulod.core.network.UserDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class EmailCodeStep { Email, Code }

/**
 * An email address, then the code emailed to it: signing in, and moving an
 * account to another address. [requestCode] sends the code; [useCode] trades
 * it in, which changes the [Session].
 */
internal class EmailCodeViewModel(
    private val requestCode: suspend (email: String) -> Unit,
    private val useCode: suspend (email: String, code: String) -> Unit,
) : ViewModel() {

    var step by mutableStateOf(EmailCodeStep.Email)
        private set
    var email by mutableStateOf("")
        private set
    var code by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var emailError by mutableStateOf<String?>(null)
        private set
    var codeError by mutableStateOf<String?>(null)
        private set

    /** A problem that belongs to no single field. */
    var message by mutableStateOf<String?>(null)
        private set

    /** Good news, e.g. "We sent a new code." */
    var notice by mutableStateOf<String?>(null)
        private set

    /** Seconds until another code may be asked for; the API holds the same minute. */
    var resendIn by mutableIntStateOf(0)
        private set

    private var countdown: Job? = null

    fun onEmail(value: String) {
        email = value.trim()
        emailError = null
        message = null
    }

    fun onCode(value: String) {
        code = value.filter(Char::isDigit).take(6)
        codeError = null
        message = null
        if (code.length == 6) verify()
    }

    fun sendCode() {
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailError = "Enter your email address, like ana@gmail.com."
            return
        }
        run {
            requestCode(email)
            step = EmailCodeStep.Code
            code = ""
            startCountdown()
        }
    }

    fun resend() = run {
        requestCode(email)
        code = ""
        notice = "We sent a new code. Use the newest one."
        startCountdown()
    }

    fun verify() {
        if (code.length == 6) run { useCode(email, code) }
    }

    fun backToEmail() {
        step = EmailCodeStep.Email
        code = ""
        codeError = null
        message = null
        notice = null
    }

    private fun run(block: suspend () -> Unit) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            message = null
            notice = null
            try {
                block()
            } catch (e: ApiException) {
                val fields = e.fieldErrors
                codeError = fields["code"]
                emailError = fields["email"]?.takeIf { step == EmailCodeStep.Email }
                if (codeError == null && emailError == null) message = fields.values.firstOrNull() ?: e.message
            } finally {
                busy = false
            }
        }
    }

    private fun startCountdown() {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (seconds in 60 downTo 1) {
                resendIn = seconds
                delay(1_000)
            }
            resendIn = 0
        }
    }
}

/** Name, mobile number and consent: what every new account adds before going further. */
internal class ProfileViewModel(private val session: Session, user: UserDto) : ViewModel() {

    var name by mutableStateOf(user.name.orEmpty())
        private set
    var mobile by mutableStateOf(formatMobile(user.mobile))
        private set
    var consent by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var nameError by mutableStateOf<String?>(null)
        private set
    var mobileError by mutableStateOf<String?>(null)
        private set
    var consentError by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val ready: Boolean get() = name.isNotBlank() && mobile.isNotBlank() && consent

    fun onName(value: String) {
        name = value
        nameError = null
    }

    fun onMobile(value: String) {
        mobile = value.filter { it.isDigit() || it == ' ' || it == '+' || it == '-' }.take(17)
        mobileError = null
    }

    fun onConsent(value: Boolean) {
        consent = value
        consentError = null
    }

    fun save() {
        if (busy) return
        viewModelScope.launch {
            busy = true
            message = null
            try {
                session.completeProfile(name, mobile, consent)
            } catch (e: ApiException) {
                nameError = e.fieldErrors["name"]
                mobileError = e.fieldErrors["mobile"]
                consentError = e.fieldErrors["consent"]
                if (e.fieldErrors.isEmpty()) message = e.message
            } finally {
                busy = false
            }
        }
    }

    fun startOver() {
        viewModelScope.launch { session.signOut() }
    }
}
