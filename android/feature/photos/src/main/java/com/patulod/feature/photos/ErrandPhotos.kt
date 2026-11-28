package com.patulod.feature.photos

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.patulod.core.auth.Session
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.model.ErrandPhoto
import com.patulod.core.model.PhotoKind
import com.patulod.core.network.ApiException
import com.patulod.core.network.ErrandDto
import com.patulod.core.network.apiCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import com.patulod.core.designsystem.Avatar
import com.patulod.core.network.UserDto

/**
 * Fetches errand photos from the API with the person's token (they are never
 * at a public address) and keeps recent ones in memory, so scrolling back and
 * forth doesn't download them again.
 */
class ErrandPhotoLoader(private val session: Session) {

    private val cache = object : LruCache<String, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun cached(errandId: String, photoId: String): ImageBitmap? = cache.get("$errandId/$photoId")

    /** The photo, shrunk to fit the screen; null if it couldn't be fetched. */
    suspend fun load(errandId: String, photoId: String): ImageBitmap? {
        cached(errandId, photoId)?.let { return it }
        return fetch("$errandId/$photoId") { session.api.photo(errandId.toLong(), photoId.toLong()) }
    }

    fun cachedPath(path: String): ImageBitmap? = cache.get(path)

    /** An image by the relative URL the API gave for it, such as a profile photo's `avatar_url`. */
    suspend fun loadPath(path: String): ImageBitmap? {
        cachedPath(path)?.let { return it }
        return fetch(path) { session.api.image(path) }
    }

    private suspend fun fetch(key: String, call: suspend () -> ResponseBody): ImageBitmap? = withContext(Dispatchers.IO) {
        try {
            val bytes = apiCall { call().use { it.bytes() } }
            decode(bytes)?.also { cache.put(key, it) }
        } catch (_: ApiException) {
            null
        }
    }

    private fun decode(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= LONGEST_EDGE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()
    }

    private companion object {
        const val CACHE_BYTES = 32 * 1024 * 1024
        const val LONGEST_EDGE = 1280
    }
}

/** The signed-in person's photo loader, provided once near the top of each app. */
val LocalErrandPhotoLoader = staticCompositionLocalOf<ErrandPhotoLoader?> { null }

/** Sends one photo to an errand: [kind] says whose and why. Answers with the errand as the API now shows it. */
suspend fun Session.addErrandPhoto(errandId: String, kind: PhotoKind, photo: Photo): ErrandDto = apiCall {
    api.addPhoto(
        id = errandId.toLong(),
        kind = kind.wire.toRequestBody("text/plain".toMediaType()),
        photo = MultipartBody.Part.createFormData("photo", "${kind.wire}.jpg", photo.bytes.toRequestBody("image/jpeg".toMediaType())),
    )
}

/** Sends a new profile photo. Answers with the account as the API now shows it. */
suspend fun Session.uploadAvatar(photo: Photo): UserDto = apiCall {
    api.uploadAvatar(MultipartBody.Part.createFormData("photo", "avatar.jpg", photo.bytes.toRequestBody("image/jpeg".toMediaType())))
}

/**
 * A person's round photo when they have one ([avatarUrl] from the API), and
 * their initial on lime when they don't or while it loads.
 */
@Composable
fun UserAvatar(name: String, avatarUrl: String?, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val loader = LocalErrandPhotoLoader.current
    val bitmap by produceState(avatarUrl?.let { loader?.cachedPath(it) }, loader, avatarUrl) {
        if (value == null && avatarUrl != null) value = loader?.loadPath(avatarUrl)
    }
    val shown = bitmap
    if (shown == null) {
        Avatar(name, modifier, size)
    } else {
        Image(
            bitmap = shown,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
        )
    }
}

/** Reads and shrinks a picked photo off the main thread. A camera file is deleted once read. */
suspend fun preparePhoto(context: Context, uri: Uri): Photo = withContext(Dispatchers.IO) {
    try {
        Photos.prepare(context, uri)
    } finally {
        Photos.discardIfCameraFile(context, uri)
    }
}

/** Starts the camera, or the photo picker; see [rememberPhotoTaker]. */
class PhotoTaker internal constructor(private val onTake: () -> Unit, private val onChoose: () -> Unit) {
    fun take() = onTake()
    fun choose() = onChoose()
}

/**
 * Camera and gallery launchers that survive the camera app taking over the
 * screen. [onPicked] gets the photo's address; [onNoCamera] runs on a phone
 * without a camera app. [name] prefixes the camera's file.
 */
@Composable
fun rememberPhotoTaker(name: String, onPicked: (Uri) -> Unit, onNoCamera: () -> Unit): PhotoTaker {
    val context = LocalContext.current
    val picked by rememberUpdatedState(onPicked)
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingUri
        pendingUri = null
        if (saved && uri != null) picked(Uri.parse(uri))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) picked(uri)
    }
    return remember(camera, gallery) {
        PhotoTaker(
            onTake = {
                val uri = Photos.newCameraUri(context, name)
                pendingUri = uri.toString()
                try {
                    camera.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    pendingUri = null
                    onNoCamera()
                }
            },
            onChoose = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
    }
}

/** Camera or gallery? Asked when a photo can come from either. */
@Composable
fun PhotoSourceDialog(title: String, onCamera: () -> Unit, onGallery: () -> Unit, onDismiss: () -> Unit) {
    val colors = PatulodTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = colors.ink) },
        text = {
            Column {
                TextButton(onClick = onCamera, modifier = Modifier.fillMaxWidth()) {
                    Text("Take a photo", style = MaterialTheme.typography.bodyLarge, color = colors.ink, modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose from your photos", style = MaterialTheme.typography.bodyLarge, color = colors.ink, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.inkSecondary) }
        },
        containerColor = colors.surface,
    )
}

/** One photo from the API, cropped to fill [modifier]; a quiet placeholder while it loads. */
@Composable
fun ErrandPhotoImage(
    errandId: String,
    photo: ErrandPhoto,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = photo.kind.label,
) {
    val colors = PatulodTheme.colors
    val loader = LocalErrandPhotoLoader.current
    val bitmap by produceState(loader?.cached(errandId, photo.id), loader, errandId, photo.id) {
        if (value == null) value = loader?.load(errandId, photo.id)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val shown = bitmap
        if (shown != null) {
            Image(shown, contentDescription = contentDescription, contentScale = contentScale, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = colors.inkTertiary, modifier = Modifier.size(24.dp))
        }
    }
}

/** What the last tile of a [PhotoStrip] offers: add a photo, with what to call it. */
data class PhotoAdd(val label: String, val busy: Boolean, val onClick: () -> Unit)

/**
 * A row of square thumbnails, and an add tile at the end when [add] is set.
 * Tapping a photo opens it.
 */
@Composable
fun PhotoStrip(
    errandId: String,
    photos: List<ErrandPhoto>,
    onOpen: (ErrandPhoto) -> Unit,
    modifier: Modifier = Modifier,
    add: PhotoAdd? = null,
    size: Dp = 84.dp,
) {
    val colors = PatulodTheme.colors
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
            ErrandPhotoImage(
                errandId = errandId,
                photo = photo,
                contentDescription = "${photo.kind.label} ${index + 1}",
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(Radii.tile))
                    .background(colors.mist)
                    .clickable(role = Role.Image, onClickLabel = "Open photo") { onOpen(photo) },
            )
        }
        if (add != null) {
            item(key = "add") { AddPhotoTile(add, size) }
        }
    }
}

/** Thumbnails of photos not sent yet (the post form), each with a way to take it out. */
@Composable
fun DraftPhotoStrip(
    photos: List<Photo>,
    onRemove: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    add: PhotoAdd? = null,
    size: Dp = 84.dp,
) {
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(photos) { index, photo ->
            Box(Modifier.size(size)) {
                Image(
                    bitmap = photo.thumbnail,
                    contentDescription = "Photo ${index + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(Radii.tile)),
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(role = Role.Button, onClickLabel = "Remove photo ${index + 1}") { onRemove(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove photo ${index + 1}", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
        if (add != null) {
            item(key = "add") { AddPhotoTile(add, size) }
        }
    }
}

@Composable
private fun AddPhotoTile(add: PhotoAdd, size: Dp) {
    val colors = PatulodTheme.colors
    Column(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(Radii.tile))
            .background(colors.mist)
            .clickable(enabled = !add.busy, role = Role.Button, onClick = add.onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (add.busy) {
            CircularProgressIndicator(Modifier.size(24.dp), color = colors.ink, strokeWidth = 2.dp)
        } else {
            Icon(Icons.Outlined.AddAPhoto, contentDescription = null, tint = colors.ink, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (add.busy) "Sending…" else add.label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One photo, full screen on black, fitted. [onRemove], when set, adds a way
 * to take it off the errand (the customer's own reference photos, while open).
 */
@Composable
fun PhotoViewer(
    errandId: String,
    photo: ErrandPhoto,
    title: String,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(Icons.Filled.Close, "Close", onDismiss)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            ErrandPhotoImage(
                errandId = errandId,
                photo = photo,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            if (onRemove != null) {
                TextButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                ) {
                    Text("Remove this photo", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                }
            }
        }
    }
}
