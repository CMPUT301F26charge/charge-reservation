package com.charge.reservation.ui

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.charge.reservation.R
import com.charge.reservation.model.Campsite
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

private const val DEFAULT_CAMPSITE_PHOTO =
    "gs://charge-reservation.firebasestorage.app/defaults/campsite-placeholder.png"

/**
 * Resolves the shared Firebase Storage photo once while the calling screen is visible.
 * @return the download URL, or null while loading or if Firebase cannot provide it.
 */
@Composable
internal fun rememberDefaultCampsitePhotoUrl(): String? {
    val url by produceState<String?>(initialValue = null) {
        try {
            value = FirebaseStorage.getInstance()
                .getReferenceFromUrl(DEFAULT_CAMPSITE_PHOTO)
                .downloadUrl
                .await()
                .toString()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Log.w("CampsitePhoto", "Could not load the default campsite photo.", exception)
        }
    }

    return url
}

/**
 * Loads and crops a campsite photo into the area supplied by the caller.
 * @param campsite the listing whose promotional photo is displayed when it loads.
 * @param defaultPhotoUrl the shared Firebase photo for missing or failed uploads.
 * @param modifier controls the size and clipping of the photo.
 */
@Composable
internal fun CampsitePhoto(
    campsite: Campsite,
    defaultPhotoUrl: String?,
    modifier: Modifier
) {
    val uploadedUrl = campsite.promoImageUrls.firstOrNull { it.isNotBlank() }
    var uploadFailed by remember(uploadedUrl) { mutableStateOf(false) }
    val imageUrl = uploadedUrl?.takeUnless { uploadFailed } ?: defaultPhotoUrl
    var imageLoaded by remember(imageUrl) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = modifier.background(colors.surfaceColorAtElevation(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (!imageLoaded) {
            Icon(
                painter = painterResource(R.drawable.ic_nav_campsites),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
        }

        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = if (imageUrl == uploadedUrl) "Photo of ${campsite.name}" else null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                onSuccess = { imageLoaded = true },
                onError = {
                    imageLoaded = false
                    if (imageUrl == uploadedUrl && imageUrl != defaultPhotoUrl) {
                        uploadFailed = true
                    }
                }
            )
        }
    }
}
