package com.charge.reservation.repository

import com.google.firebase.functions.FirebaseFunctions

/**
 * Requests administrator-authorized removal of owner privileges.
 */
class OwnerPrivilegeRepository(
    private val functions: FirebaseFunctions =
        FirebaseFunctions.getInstance()
) {
    fun removeOwnerPrivileges(
        ownerId: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        functions
            .getHttpsCallable("removeOwnerPrivileges")
            .call(mapOf("ownerId" to ownerId))
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }
}
