package com.patulod.rider.application

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.auth.Session
import com.patulod.core.network.ApiException
import com.patulod.core.network.apiCall
import com.patulod.feature.photos.Photo
import com.patulod.feature.photos.Photos
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Sending a renewed license: its new expiry date and a photo, for an administrator to check. */
@HiltViewModel
internal class LicenseRenewalViewModel @Inject constructor(
    private val session: Session,
    @ApplicationContext private val app: Context,
) : ViewModel() {
    var expiry by mutableStateOf<LocalDate?>(null)
        private set
    var photo by mutableStateOf<Photo?>(null)
    var preparing by mutableStateOf(false)
        private set
    var submitting by mutableStateOf(false)
        private set

    /** Problems by API field name: license_expires_on, license_photo. */
    var errors by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val ready: Boolean get() = expiry != null && photo != null && !preparing && !submitting

    fun onExpiry(value: LocalDate) {
        expiry = value
        errors = errors - "license_expires_on"
    }

    fun say(text: String) {
        message = text
    }

    fun usePhoto(uri: Uri) {
        preparing = true
        viewModelScope.launch {
            try {
                photo = withContext(Dispatchers.IO) {
                    try {
                        Photos.prepare(app, uri)
                    } finally {
                        Photos.discardIfCameraFile(app, uri)
                    }
                }
                errors = errors - PhotoSlot.License.field
                message = null
            } catch (_: IOException) {
                message = "That photo couldn't be read. Try taking it again."
            } catch (_: SecurityException) {
                message = "Komyuter wasn't allowed to open that photo. Try another."
            } finally {
                preparing = false
            }
        }
    }

    /** [onSent] runs once the server has it; the account then says a renewal is waiting. */
    fun submit(onSent: () -> Unit) {
        val date = expiry
        val image = photo
        if (!ready || date == null || image == null) return
        viewModelScope.launch {
            submitting = true
            message = null
            try {
                val field = PhotoSlot.License.field
                val user = apiCall {
                    session.api.renewLicense(
                        date.toString().toRequestBody("text/plain".toMediaType()),
                        MultipartBody.Part.createFormData(field, "$field.jpg", image.bytes.toRequestBody("image/jpeg".toMediaType())),
                    )
                }
                session.updated(user)
                onSent()
            } catch (e: ApiException) {
                errors = e.fieldErrors
                message = if (e.fieldErrors.isEmpty()) e.message else "Check the items marked in red."
                // 403: no longer an approved rider. Re-reading the account shows why.
                if (e.status == 403) session.refresh()
            } finally {
                submitting = false
            }
        }
    }
}
