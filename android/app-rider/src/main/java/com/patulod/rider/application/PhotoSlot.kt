package com.patulod.rider.application

/** The three photos an application carries, under the API's field names. */
internal enum class PhotoSlot(val field: String, val label: String, val hint: String, val cameraOnly: Boolean) {
    License("license_photo", "Driver's license", "The front, all four corners in the frame, every word readable.", cameraOnly = false),
    Orcr("orcr_photo", "OR/CR", "The whole page, with the plate number readable.", cameraOnly = false),
    Selfie("selfie", "Selfie with your license", "Hold your license beside your face, in good light.", cameraOnly = true),
}
