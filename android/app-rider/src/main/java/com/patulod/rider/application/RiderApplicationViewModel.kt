package com.patulod.rider.application

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.auth.Session
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import com.patulod.core.network.ApiException
import com.patulod.core.network.RiderApplicationDto
import com.patulod.core.network.apiCall
import com.patulod.feature.photos.Photo
import com.patulod.feature.photos.Photos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate

/**
 * The rider application: what was sent before, and the form for sending one
 * (plan §5.2). Approval itself happens in the admin portal; the [Session]
 * learns of it the next time the account is read.
 */
@HiltViewModel
internal class RiderApplicationViewModel @Inject constructor(
    private val session: Session,
    @ApplicationContext private val app: Context,
) : ViewModel() {

    /** The last application sent, or null if there has never been one. */
    var application by mutableStateOf<RiderApplicationDto?>(null)
        private set

    /** Make and model, "Honda Click 125i": customers see it on offers and at the pickup. */
    var model by mutableStateOf("")
        private set
    var color by mutableStateOf("")
        private set
    /** The four digits of the model year, as typed. */
    var year by mutableStateOf("")
        private set
    var plate by mutableStateOf("")
        private set
    var licenseNumber by mutableStateOf("")
        private set
    var expiry by mutableStateOf<LocalDate?>(null)
        private set
    var isAdult by mutableStateOf(false)
        private set

    /** Registered to the applicant; null until they say. Someone else's needs the owner's authorization. */
    var ownsMotorcycle by mutableStateOf<Boolean?>(null)
        private set

    /** The photos this application needs. */
    val slots: List<PhotoSlot> get() = PhotoSlot.entries.filter { it != PhotoSlot.OwnerAuthorization || ownsMotorcycle == false }
    val photos = mutableStateMapOf<PhotoSlot, Photo>()

    /** The slot whose photo is being read and compressed. */
    var preparing by mutableStateOf<PhotoSlot?>(null)
        private set
    var submitting by mutableStateOf(false)
        private set
    var checking by mutableStateOf(false)
        private set

    /** Problems by API field name: plate_number, license_photo, … */
    var errors by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val ready: Boolean
        get() = model.isNotBlank() && year.length == 4 && color.isNotBlank() && plate.isNotBlank() && licenseNumber.isNotBlank() && expiry != null &&
            isAdult && ownsMotorcycle != null && slots.all { it in photos } && preparing == null && !submitting

    init {
        load()
    }

    /** Fetches the last application, and fills the form from it for a second try. */
    fun load() {
        viewModelScope.launch {
            try {
                val response = apiCall { session.api.riderApplication() }
                application = response.body()
                application?.let { last ->
                    if (model.isBlank()) model = last.vehicleModel.orEmpty()
                    if (color.isBlank()) color = last.vehicleColor.orEmpty()
                    if (year.isBlank()) year = last.vehicleYear?.toString().orEmpty()
                    if (plate.isBlank()) plate = last.plateNumber
                    if (licenseNumber.isBlank()) licenseNumber = last.licenseNumber
                    if (ownsMotorcycle == null) ownsMotorcycle = last.ownsMotorcycle
                    if (expiry == null) expiry = LocalDate.parse(last.licenseExpiresOn).takeIf { it.isAfter(LocalDate.now()) }
                }
            } catch (_: ApiException) {
                // The status screen works without the details; the form starts empty.
            }
        }
    }

    /** Re-reads the account (has an administrator decided?) and the application. */
    fun checkAgain() {
        if (checking) return
        viewModelScope.launch {
            checking = true
            try {
                session.refresh()
                load()
            } finally {
                checking = false
            }
        }
    }

    fun onModel(value: String) {
        model = value.take(60)
        errors = errors - "vehicle_model"
    }

    fun onColor(value: String) {
        color = value.take(30)
        errors = errors - "vehicle_color"
    }

    fun onYear(value: String) {
        year = value.filter { it in '0'..'9' }.take(4)
        errors = errors - "vehicle_year"
    }

    fun onPlate(value: String) {
        plate = value.uppercase().take(16)
        errors = errors - "plate_number"
    }

    fun onLicenseNumber(value: String) {
        licenseNumber = value.uppercase().take(32)
        errors = errors - "license_number"
    }

    fun onAdult(value: Boolean) {
        isAdult = value
        errors = errors - "is_adult"
    }

    fun onOwnsMotorcycle(value: Boolean) {
        ownsMotorcycle = value
        errors = errors - "owns_motorcycle"
    }

    fun onExpiry(value: LocalDate) {
        expiry = value
        errors = errors - "license_expires_on"
    }

    fun say(text: String) {
        message = text
    }

    fun usePhoto(slot: PhotoSlot, uri: Uri) {
        preparing = slot
        viewModelScope.launch {
            try {
                photos[slot] = withContext(Dispatchers.IO) {
                    try {
                        Photos.prepare(app, uri)
                    } finally {
                        Photos.discardIfCameraFile(app, uri)
                    }
                }
                errors = errors - slot.field
                message = null
            } catch (_: IOException) {
                message = "That photo couldn't be read. Try taking it again."
            } catch (_: SecurityException) {
                message = "Komyuter wasn't allowed to open that photo. Try another."
            } finally {
                preparing = null
            }
        }
    }

    fun submit() {
        if (!ready) return
        viewModelScope.launch {
            submitting = true
            message = null
            try {
                val text = "text/plain".toMediaType()
                val fields = mapOf(
                    "vehicle_type" to "motorcycle",
                    "vehicle_model" to model.trim(),
                    "vehicle_color" to color.trim(),
                    "vehicle_year" to year,
                    "plate_number" to plate.trim(),
                    "license_number" to licenseNumber.trim(),
                    "license_expires_on" to expiry.toString(),
                    "is_adult" to if (isAdult) "1" else "0",
                    "owns_motorcycle" to if (ownsMotorcycle == true) "1" else "0",
                ).mapValues { (_, value) -> value.toRequestBody(text) }
                val jpeg = "image/jpeg".toMediaType()
                val parts = slots.map { slot ->
                    MultipartBody.Part.createFormData(slot.field, "${slot.field}.jpg", photos.getValue(slot).bytes.toRequestBody(jpeg))
                }

                application = apiCall { session.api.submitRiderApplication(fields, parts) }
                photos.clear()
                // The account now reads "pending", which moves the app to the status screen.
                session.refresh()
            } catch (e: ApiException) {
                errors = e.fieldErrors
                message = if (e.fieldErrors.isEmpty()) e.message else "Check the items marked in red."
            } finally {
                submitting = false
            }
        }
    }
}
