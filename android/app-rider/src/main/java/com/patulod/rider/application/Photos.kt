package com.patulod.rider.application

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The three photos an application carries, under the API's field names. */
internal enum class PhotoSlot(val field: String, val label: String, val hint: String, val cameraOnly: Boolean) {
    License("license_photo", "Driver's license", "The front, all four corners in the frame, every word readable.", cameraOnly = false),
    Orcr("orcr_photo", "OR/CR", "The whole page, with the plate number readable.", cameraOnly = false),
    Selfie("selfie", "Selfie with your license", "Hold your license beside your face, in good light.", cameraOnly = true),
}

/** A photo ready to send: compressed JPEG bytes, and a small copy to show. */
internal class Photo(val bytes: ByteArray, val thumbnail: ImageBitmap)

internal object Photos {
    private const val LONGEST_EDGE = 1920
    private const val QUALITY = 85

    /**
     * Reads the photo at [uri] upright, scaled to fit 1920 px, as a JPEG of a
     * few hundred kilobytes: readable for review, light on mobile data. (On
     * Android 8, before ImageDecoder, a sideways photo stays sideways.)
     */
    fun prepare(context: Context, uri: Uri): Photo {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = min(1f, LONGEST_EDGE.toFloat() / max(info.size.width, info.size.height))
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            decodeSampled(LONGEST_EDGE) { options -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } }
        }

        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
            out.toByteArray()
        }
        bitmap.recycle()

        val thumbnail = decodeSampled(240) { options -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
        return Photo(bytes, thumbnail.asImageBitmap())
    }

    /** A new file for the camera app to write into, shared through this app's FileProvider. */
    fun newCameraUri(context: Context, name: String): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return FileProvider.getUriForFile(context, cameraAuthority(context), File(dir, "$name-${System.currentTimeMillis()}.jpg"))
    }

    /** Camera files are only a hand-over; once read, they go. */
    fun discardIfCameraFile(context: Context, uri: Uri) {
        if (uri.authority == cameraAuthority(context)) context.contentResolver.delete(uri, null, null)
    }

    private fun cameraAuthority(context: Context) = "${context.packageName}.camera"

    private fun decodeSampled(edge: Int, decode: (BitmapFactory.Options) -> Bitmap?): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        if (bounds.outWidth <= 0) throw IOException("Not an image")
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= edge) sample *= 2
        return decode(BitmapFactory.Options().apply { inSampleSize = sample }) ?: throw IOException("Not an image")
    }
}
