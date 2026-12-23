package com.patulod.core.designsystem

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.patulod.core.model.GeoPoint
import java.util.Locale

/*
 * Hand-offs to the apps people already use: the dialler for a call, the mail
 * app for a message to support, and the maps app for directions (plan §5.2, "directions externally"). Each returns
 * false when nothing on the phone can take the intent, so the caller can say
 * so instead of failing silently.
 */

/** Opens the dialler with [phone] filled in. Needs no call permission. */
fun Context.dial(phone: String): Boolean {
    val digits = phone.filter { it.isDigit() || it == '+' }
    return launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
}

/** Opens the mail app with a message to [address] started. */
fun Context.email(address: String, subject: String): Boolean =
    launch(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address?subject=${Uri.encode(subject)}")))

/**
 * Opens the maps app at [point], labelled [query], or searching for [query]
 * (e.g. "88 Marcoville, Sto. Tomas, Baguio City") when the point is unknown.
 */
fun Context.openMaps(query: String, point: GeoPoint? = null): Boolean {
    val uri = if (point != null) {
        val at = String.format(Locale.US, "%.6f,%.6f", point.latitude, point.longitude)
        "geo:$at?q=" + Uri.encode("$at($query)")
    } else {
        "geo:0,0?q=" + Uri.encode(query)
    }
    return launch(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
}

/** Opens this app's notification settings, the only way back after notifications were refused. */
fun Context.openNotificationSettings(): Boolean =
    launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

private fun Context.launch(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}
