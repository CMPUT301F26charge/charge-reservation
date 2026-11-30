// Loads admin management details and delegates destructive actions to Cloud Functions.
package com.charge.reservation.admin

import com.charge.reservation.model.Campsite
import com.charge.reservation.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

data class AdminCampsiteRecord(
    val campsite: Campsite,
    val ownerName: String,
    val ownerEmail: String
)

data class AdminRemovalSummary(
    val confirmedReservations: Int = 0,
    val lotteryRecords: Int = 0,
    val ownedCampsites: Int = 0,
    val ownedLotteries: Int = 0
)

data class AdminNotificationLog(
    val id: String,
    val senderId: String?,
    val recipientId: String,
    val type: String,
    val content: String,
    val createdAt: String,
    val lotteryId: String?,
    val reservationId: String?,
    val campsiteId: String?,
    val sendStatus: String,
    val announcementId: String?
)

class AdminManagementRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) {
    private suspend fun requireAdmin() {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in first.")
        val admin = db.collection("users").document(uid).get(Source.SERVER).await()
        if (!admin.exists() || admin.getBoolean("isAdmin") != true ||
            admin.getBoolean("removed") == true
        ) throw IllegalStateException("Administrator access required.")
    }

    suspend fun loadCampsites(): List<AdminCampsiteRecord> {
        requireAdmin()
        val profiles = db.collection("users").get(Source.SERVER).await()
            .documents.associateBy { it.id }

        return db.collection("campsites").get(Source.SERVER).await().documents.map { doc ->
            val ownerId = doc.getString("ownerId").orEmpty()
            val owner = profiles[ownerId]
            AdminCampsiteRecord(
                campsite = Campsite(
                    id = doc.id,
                    ownerId = ownerId,
                    name = doc.getString("name").orEmpty(),
                    description = doc.getString("description").orEmpty(),
                    promoImageUrls = (doc.get("promoImageUrls") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                    tags = (doc.get("tags") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                    maxOccupancy = doc.getLong("maxOccupancy")?.toInt(),
                    pricePerNight = doc.getDouble("pricePerNight"),
                    averageRating = doc.getDouble("averageRating"),
                    ratingCount = doc.getLong("ratingCount")?.toInt() ?: 0,
                    removed = doc.getBoolean("removed") ?: false,
                    rules = doc.getString("rules").orEmpty(),
                    cancellationPolicy = doc.getString("cancellationPolicy").orEmpty(),
                    location = doc.getString("location").orEmpty(),
                    latitude = doc.getDouble("latitude"),
                    longitude = doc.getDouble("longitude")
                ),
                ownerName = owner?.getString("name") ?: "Unknown owner",
                ownerEmail = owner?.getString("email").orEmpty()
            )
        }.sortedBy { it.campsite.name.lowercase() }
    }

    suspend fun loadProfiles(): List<UserProfile> {
        requireAdmin()
        return db.collection("users").get(Source.SERVER).await().documents.map { doc ->
            UserProfile(
                id = doc.id,
                name = doc.getString("name").orEmpty(),
                email = doc.getString("email").orEmpty(),
                phoneNumber = doc.getString("phoneNumber").orEmpty(),
                profileImageUrl = doc.getString("profileImageUrl"),
                notificationEnabled = doc.getBoolean("notificationEnabled") ?: true,
                isEntrant = doc.getBoolean("isEntrant") ?: true,
                isOwner = doc.getBoolean("isOwner") ?: false,
                isAdmin = doc.getBoolean("isAdmin") ?: false,
                removed = doc.getBoolean("removed") ?: false
            )
        }.sortedBy { it.name.lowercase() }
    }

    suspend fun loadNotificationLogs(): List<AdminNotificationLog> {
        requireAdmin()
        return db.collection("notifications").get(Source.SERVER).await().documents.map { doc ->
            AdminNotificationLog(
                id = doc.id,
                senderId = doc.getString("senderId"),
                recipientId = doc.getString("recipientId").orEmpty(),
                type = doc.getString("type") ?: "SYSTEM",
                content = doc.getString("content").orEmpty(),
                createdAt = doc.getTimestamp("createdAt")?.toDate()?.toInstant()?.toString()
                    ?: doc.getString("createdAt").orEmpty(),
                lotteryId = doc.getString("lotteryId"),
                reservationId = doc.getString("reservationId"),
                campsiteId = doc.getString("campsiteId"),
                sendStatus = doc.getString("sendStatus") ?: "PENDING",
                announcementId = doc.getString("announcementId")
            )
        }.sortedByDescending { it.createdAt }
    }

    suspend fun campsiteRemovalSummary(id: String): AdminRemovalSummary {
        requireAdmin()
        val reservations = db.collection("reservations")
            .whereEqualTo("campsiteId", id).whereEqualTo("status", "CONFIRMED")
            .get(Source.SERVER).await()
        val lotteries = db.collection("lotteries")
            .whereArrayContains("campsiteIds", id).get(Source.SERVER).await()
        return AdminRemovalSummary(reservations.size(), lotteries.size())
    }

    suspend fun profileRemovalSummary(id: String): AdminRemovalSummary {
        requireAdmin()
        val reservations = db.collection("reservations")
            .whereEqualTo("entrantId", id).whereEqualTo("status", "CONFIRMED")
            .get(Source.SERVER).await()
        val campsites = db.collection("campsites")
            .whereEqualTo("ownerId", id).whereEqualTo("removed", false)
            .get(Source.SERVER).await()
        val lotteries = db.collection("lotteries")
            .whereEqualTo("ownerId", id).get(Source.SERVER).await()
        val entries = db.collection("lotteryParticipations")
            .whereEqualTo("entrantId", id).get(Source.SERVER).await()
        return AdminRemovalSummary(
            confirmedReservations = reservations.size(),
            lotteryRecords = entries.size(),
            ownedCampsites = campsites.size(),
            ownedLotteries = lotteries.size()
        )
    }

    suspend fun removeCampsite(id: String) {
        requireAdmin()
        functions.getHttpsCallable("adminRemoveCampsite")
            .call(mapOf("campsiteId" to id)).await()
    }

    suspend fun removeProfile(id: String) {
        requireAdmin()
        functions.getHttpsCallable("adminRemoveProfile")
            .call(mapOf("userId" to id)).await()
    }

    /**
     * Revokes an owner's role and cleans up their listings and future reservations.
     *
     * @param targetId the active non-admin owner whose privileges are being revoked.
     * @throws IllegalStateException if the caller or target is ineligible.
     */
    suspend fun removeOwnerRole(targetId: String) {
        val adminId = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in first.")
        requireAdmin()
        require(targetId != adminId) { "You cannot remove your own owner role." }

        val target = db.collection("users").document(targetId).get(Source.SERVER).await()
        check(target.exists() && target.getBoolean("removed") != true) {
            "This profile is unavailable."
        }
        check(target.getBoolean("isAdmin") != true) {
            "An administrator's owner role cannot be removed here."
        }

        functions.getHttpsCallable("removeOwnerPrivileges")
            .call(mapOf("ownerId" to targetId)).await()
    }
}
