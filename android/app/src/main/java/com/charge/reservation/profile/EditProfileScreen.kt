// Edits the user's contact information and profile picture.
package com.charge.reservation.profile

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.charge.reservation.R
import com.charge.reservation.model.UserProfile
import com.charge.reservation.ui.CampsiteDetailSection

/**
 * Allows users to edit personal information and manage
 * their profile picture.
 *
 * Firestore operations are handled by the repository.
 * @param profile the current profile used to prefill the form.
 * @param isSaving disables editing while a save or picture removal runs.
 * @param saveError the error from saving or removing the picture.
 * @param onRemoveImage removes the saved picture, or is null when unavailable.
 * @param onSave receives the validated contact fields and optional selected picture.
 */
@Composable
fun EditProfileScreen(
    profile: UserProfile,
    isSaving: Boolean,
    saveError: String,
    onRemoveImage: (() -> Unit)? = null,
    onSave: (String, String, String, Uri?) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    var name by rememberSaveable(profile.id) {
        mutableStateOf(profile.name)
    }

    var email by rememberSaveable(profile.id) {
        mutableStateOf(profile.email)
    }

    var phoneNumber by rememberSaveable(profile.id) {
        mutableStateOf(profile.phoneNumber)
    }

    var validationError by remember {
        mutableStateOf("")
    }

    var imageError by remember {
        mutableStateOf("")
    }

    var showRemoveDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var selectedImageUri by rememberSaveable(profile.id) {
        mutableStateOf<Uri?>(null)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }

                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                }

                if (options.outWidth > 0 &&
                    options.outHeight > 0
                ) {
                    selectedImageUri = uri
                    imageError = ""
                } else {
                    imageError = "Please select a valid image."
                }
            } catch (exception: Exception) {
                imageError = "Unable to read the selected image."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Personal Information",
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface
        )

        val imageToDisplay: Any? =
            selectedImageUri ?: profile.profileImageUrl

        var imageLoadFailed by remember(imageToDisplay) {
            mutableStateOf(false)
        }

        CampsiteDetailSection("Profile picture") {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (imageToDisplay != null && !imageLoadFailed) {
                    AsyncImage(
                        model = imageToDisplay,
                        contentDescription = "Profile picture",
                        modifier = Modifier.size(96.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        onError = { imageLoadFailed = true }
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_profile),
                        contentDescription = "Default profile picture",
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            if (imageToDisplay == null || imageLoadFailed) {
                Text(
                    if (imageLoadFailed) "Unable to load profile picture."
                    else "No profile picture selected"
                )
            }

            OutlinedButton(
                onClick = { imagePicker.launch("image/*") },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Choose Profile Picture")
            }

            if (selectedImageUri != null) {
                Text(
                    text = "New picture selected. Save to upload.",
                    style = MaterialTheme.typography.bodySmall
                )

                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        selectedImageUri = null
                        imageError = ""
                    }
                ) {
                    Text("Discard Selected Picture")
                }
            }

            if (profile.profileImageUrl != null &&
                onRemoveImage != null
            ) {
                OutlinedButton(
                    onClick = { showRemoveDialog = true },
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Remove Profile Picture")
                }
            }

            if (imageError.isNotEmpty()) {
                Text(
                    text = imageError,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        CampsiteDetailSection("Contact details") {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    validationError = ""
                },
                label = { Text("Name") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    validationError = ""
                },
                label = { Text("Email") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it
                    validationError = ""
                },
                label = { Text("Phone number (optional)") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError.isNotEmpty()) {
                Text(
                    text = validationError,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        if (saveError.isNotEmpty()) {
            Text(
                text = saveError,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val updatedName = name.trim()
                val updatedEmail = email.trim()
                val updatedPhone = phoneNumber.trim()

                validationError = when {
                    updatedName.isBlank() ->
                        "Please enter your name."

                    updatedEmail.isBlank() ->
                        "Please enter your email address."

                    !Patterns.EMAIL_ADDRESS.matcher(
                        updatedEmail
                    ).matches() ->
                        "Please enter a valid email address."

                    selectedImageUri != null && imageLoadFailed ->
                        "Please select a valid image."

                    else -> ""
                }

                if (validationError.isEmpty()) {
                    onSave(
                        updatedName,
                        updatedEmail,
                        updatedPhone,
                        selectedImageUri
                    )
                }
            }
        ) {
            if (isSaving) {
                CircularProgressIndicator()
            } else {
                Text("Save Changes")
            }
        }
    }

    if (showRemoveDialog && onRemoveImage != null) {
        AlertDialog(
            onDismissRequest = {
                showRemoveDialog = false
            },
            title = { Text("Remove Profile Picture?") },
            shape = MaterialTheme.shapes.large,
            containerColor = colors.surface,
            text = {
                Text("Your default profile picture will be displayed.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveDialog = false
                        selectedImageUri = null
                        imageError = ""
                        onRemoveImage()
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRemoveDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}