// Resolves the campsite heading shown in reservation lists and details.
package com.charge.reservation.reservation

/**
 * Finds a campsite name for a booking heading.
 * @param campsiteId the ID stored on the reservation.
 * @return the nonblank name, or "Campsite unavailable" if the listing is absent.
 */
internal fun Map<String, String>.bookingCampsiteName(campsiteId: String): String =
    this[campsiteId]?.trim()?.takeIf { it.isNotEmpty() } ?: "Campsite unavailable"
