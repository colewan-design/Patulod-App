package com.patulod.rider.application

/** The three photos an application carries, under the API's field names. */
internal enum class PhotoSlot(val field: String, val label: String, val hint: String, val cameraOnly: Boolean) {
    License("license_photo", "Professional driver's license", "The front, all four corners in the frame, every word readable.", cameraOnly = false),
    Orcr("orcr_photo", "OR/CR", "The whole page, with the plate number readable.", cameraOnly = false),
    Selfie("selfie", "Selfie with your license", "Hold your license beside your face, in good light.", cameraOnly = true),
    OwnerAuthorization("owner_authorization", "Owner's authorization", "A letter saying you may use the motorcycle, signed by the owner named on the OR/CR.", cameraOnly = false),
}
