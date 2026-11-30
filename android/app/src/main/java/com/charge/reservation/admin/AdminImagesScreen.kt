package com.charge.reservation.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.charge.reservation.model.AdminImage
import com.charge.reservation.model.AdminImageType
import com.charge.reservation.repository.AdminImageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Connects the administrator image screen to Firebase.
 */
@Composable
fun AdminImagesRoute() {

    val repository = remember { AdminImageRepository() }
    val scope = rememberCoroutineScope()

    var images by remember {
        mutableStateOf<List<AdminImage>>(emptyList())
    }

    var selectedImage by remember {
        mutableStateOf<AdminImage?>(null)
    }

    var loading by remember {
        mutableStateOf(true)
    }

    var removing by remember {
        mutableStateOf(false)
    }

    var loadError by remember {
        mutableStateOf("")
    }

    var message by remember {
        mutableStateOf("")
    }

    var retryCount by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(retryCount) {
        loading = true
        loadError = ""

        try {
            images = repository.loadImages().distinct()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            loadError = "Unable to load images."
        } finally {
            loading = false
        }
    }

    AdminImagesScreen(
        images = images,
        selectedImage = selectedImage,
        loading = loading,
        removing = removing,
        loadError = loadError,
        message = message,
        onRetry = {
            retryCount++
        },
        onSelectImage = { image ->
            selectedImage = image
            message = ""
        },
        onRemoveImage = { image ->
            if (!removing) {
                removing = true
                message = ""

                scope.launch {
                    try {
                        repository.removeImage(image)

                        images = images.filterNot {
                            it == image
                        }

                        selectedImage = null
                        message = "Image removed successfully."

                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        message = "Remove failed. Please try again."
                    } finally {
                        removing = false
                    }
                }
            }
        }
    )
}

/**
 * Displays uploaded images and provides a removal confirmation.
 */
@Composable
fun AdminImagesScreen(
    images: List<AdminImage>,
    selectedImage: AdminImage?,
    loading: Boolean,
    removing: Boolean,
    loadError: String,
    message: String,
    onRetry: () -> Unit,
    onSelectImage: (AdminImage?) -> Unit,
    onRemoveImage: (AdminImage) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Browse Images",
            fontSize = 28.sp
        )

        if (message.isNotEmpty() && selectedImage == null) {
            Text(message)
        }

        when {
            loading -> {
                CircularProgressIndicator()
            }

            loadError.isNotEmpty() -> {
                Text(loadError)

                Button(onClick = onRetry) {
                    Text("Retry")
                }
            }

            images.isEmpty() -> {
                Text("No uploaded images found.")
            }

            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = images,
                        key = {
                            "${it.type}-${it.documentId}-${it.url}"
                        }
                    ) { image ->

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectImage(image)
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                AdminImagePreview(
                                    url = image.url,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                )

                                Text(
                                    text = image.name,
                                    fontSize = 20.sp
                                )

                                Text(
                                    if (image.type == AdminImageType.PROFILE)
                                        "Profile Image"
                                    else
                                        "Campsite Image"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedImage != null) {
        AlertDialog(
            onDismissRequest = {
                if (!removing) {
                    onSelectImage(null)
                }
            },
            title = {
                Text(selectedImage.name)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AdminImagePreview(
                        url = selectedImage.url,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    )

                    Text(
                        "Remove this image? The associated profile " +
                                "or campsite will not be deleted."
                    )

                    if (message.isNotEmpty()) {
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !removing,
                    onClick = {
                        onRemoveImage(selectedImage)
                    }
                ) {
                    Text(
                        if (removing) "Removing..."
                        else "Remove Image"
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !removing,
                    onClick = {
                        onSelectImage(null)
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Displays an image or a placeholder when loading fails.
 */
@Composable
private fun AdminImagePreview(
    url: String,
    modifier: Modifier = Modifier
) {
    var failed by remember(url) {
        mutableStateOf(false)
    }

    if (failed || url.isBlank()) {
        Box(
            modifier = modifier.background(
                MaterialTheme.colorScheme.surfaceVariant
            ),
            contentAlignment = Alignment.Center
        ) {
            Text("Image unavailable")
        }
    } else {
        AsyncImage(
            model = url,
            contentDescription = "Uploaded image",
            modifier = modifier,
            contentScale = ContentScale.Fit,
            onError = {
                failed = true
            }
        )
    }
}