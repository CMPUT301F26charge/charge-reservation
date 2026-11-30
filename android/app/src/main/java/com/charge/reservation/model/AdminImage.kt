package com.charge.reservation.model

/**
 * Identifies whether an uploaded image belongs to
 * a user profile or a campsite.
 */
enum class AdminImageType {
    PROFILE,
    CAMPSITE
}

/**
 * Represents an uploaded image available for administrator review.
 *
 * @property documentId ID of the associated profile or campsite
 * @property name name of the associated profile or campsite
 * @property url saved image URL
 * @property type source of the image
 */
data class AdminImage(
    val documentId: String,
    val name: String,
    val url: String,
    val type: AdminImageType
)