package com.charge.reservation.repository

import com.charge.reservation.model.AdminImage
import com.charge.reservation.model.AdminImageType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Loads uploaded profile and campsite images and allows
 * administrators to remove their saved image references.
 */
class AdminImageRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    /**
     * Loads currently referenced profile and campsite images.
     */
    suspend fun loadImages(): List<AdminImage> {

        val userId = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in first.")

        val admin = firestore.collection("users")
            .document(userId)
            .get(Source.SERVER)
            .await()

        if (!admin.exists() ||
            admin.getBoolean("isAdmin") != true ||
            admin.getBoolean("removed") == true
        ) {
            throw IllegalStateException("Administrator access required.")
        }

        val images = mutableListOf<AdminImage>()

        val profiles = firestore.collection("users")
            .get(Source.SERVER)
            .await()

        for (document in profiles.documents) {

            val url = document.getString("profileImageUrl")

            if (!url.isNullOrBlank()) {
                images.add(
                    AdminImage(
                        documentId = document.id,
                        name = document.getString("name") ?: "Unknown user",
                        url = url,
                        type = AdminImageType.PROFILE
                    )
                )
            }
        }

        val campsites = firestore.collection("campsites")
            .get(Source.SERVER)
            .await()

        for (document in campsites.documents) {

            val urls = (document.get("promoImageUrls") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()

            for (url in urls) {
                if (url.isNotBlank()) {
                    images.add(
                        AdminImage(
                            documentId = document.id,
                            name = document.getString("name")
                                ?: "Unknown campsite",
                            url = url,
                            type = AdminImageType.CAMPSITE
                        )
                    )
                }
            }
        }

        return images
    }

    /**
     * Removes the selected image reference while preserving
     * the associated profile or campsite.
     */
    suspend fun removeImage(image: AdminImage) {

        val userId = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in first.")

        val adminReference = firestore.collection("users")
            .document(userId)

        val collection = when (image.type) {
            AdminImageType.PROFILE -> "users"
            AdminImageType.CAMPSITE -> "campsites"
        }

        val imageReference = firestore.collection(collection)
            .document(image.documentId)

        firestore.runTransaction { transaction ->

            val admin = transaction.get(adminReference)

            if (!admin.exists() ||
                admin.getBoolean("isAdmin") != true ||
                admin.getBoolean("removed") == true
            ) {
                throw IllegalStateException(
                    "Administrator access required."
                )
            }

            val document = transaction.get(imageReference)

            if (!document.exists()) {
                throw IllegalStateException(
                    "Associated record not found."
                )
            }

            when (image.type) {

                AdminImageType.PROFILE -> {

                    if (document.getString("profileImageUrl") != image.url) {
                        throw IllegalStateException(
                            "Profile image has already changed."
                        )
                    }

                    transaction.update(
                        imageReference,
                        "profileImageUrl",
                        null
                    )
                }

                AdminImageType.CAMPSITE -> {

                    val urls = (document.get("promoImageUrls") as? List<*>)
                        ?.filterIsInstance<String>()
                        .orEmpty()

                    if (image.url !in urls) {
                        throw IllegalStateException(
                            "Campsite image has already changed."
                        )
                    }

                    transaction.update(
                        imageReference,
                        "promoImageUrls",
                        FieldValue.arrayRemove(image.url)
                    )
                }
            }

            Unit

        }.await()
    }
}