const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore } = require("firebase-admin/firestore");

async function moderateReview(db, request) {
    if (!request.auth) {
        throw new HttpsError("unauthenticated", "Sign in required.");
    }

    const { campsiteId, raterId, action } = request.data || {};

    if (
        typeof campsiteId !== "string" ||
        typeof raterId !== "string" ||
        !campsiteId || !raterId ||
        campsiteId.includes("/") || raterId.includes("/") ||
        !["removeRating", "removeReview"].includes(action)
    ) {
        throw new HttpsError("invalid-argument", "Invalid moderation request.");
    }



    return db.runTransaction(async (transaction) => {
        const admin = await transaction.get(
            db.collection("users").doc(request.auth.uid)
        );

        if (!admin.exists ||
            admin.get("isAdmin") !== true ||
            admin.get("removed") === true) {
            throw new HttpsError("permission-denied", "Administrator access required.");
        }

        const ref = db.collection("ratings")
            .doc(`${campsiteId}_${raterId}`);

        const rating = await transaction.get(ref);

        if (!rating.exists) {
            throw new HttpsError("not-found", "Rating no longer exists.");
        }

        if (action === "removeReview") {
            transaction.update(ref, { text: null });
        } else {
            const campsite = db.collection("campsites").doc(campsiteId);
            const ratings = await transaction.get(
                db.collection("ratings").where("campsiteId", "==", campsiteId)
            );

            const remaining = ratings.docs
                .filter(doc => doc.id !== ref.id)
                .map(doc => doc.get("score"))
                .filter(score => Number.isInteger(score) && score >= 1 && score <= 5);

            const total = remaining.reduce((sum, score) => sum + score, 0);

            transaction.delete(ref);
            transaction.update(campsite, {
                ratingCount: remaining.length,
                ratingTotal: total,
                averageRating: remaining.length ? total / remaining.length : null
            });
        }

        return { success: true };
    });
}

exports.moderateReview = onCall(
    request => moderateReview(getFirestore(), request)
);

exports.moderateReviewTransaction = moderateReview;