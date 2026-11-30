const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

exports.sendReservationMessage = onCall(async (request) => {
    const uid = request.auth?.uid;

    if (!uid) {
        throw new HttpsError("unauthenticated", "Sign in required.");
    }

    const { reservationId, content } = request.data || {};

    if (typeof reservationId !== "string" ||
        !reservationId || reservationId.includes("/") ||
        typeof content !== "string" ||
        !content.trim() || content.length > 4000) {
        throw new HttpsError("invalid-argument", "Invalid message.");
    }

    const db = getFirestore();

    return db.runTransaction(async (transaction) => {
        const owner = await transaction.get(db.collection("users").doc(uid));
        const reservation = await transaction.get(
            db.collection("reservations").doc(reservationId)
        );

        if (!owner.exists ||
            owner.get("isOwner") !== true ||
            owner.get("removed") === true ||
            !reservation.exists) {
            throw new HttpsError("permission-denied", "Access denied.");
        }

        const campsiteId = reservation.get("campsiteId");
        const recipientId = reservation.get("entrantId");

        const campsite = await transaction.get(
            db.collection("campsites").doc(campsiteId)
        );

        const checkout = reservation.get("checkOutDate");
        const lotteryId = reservation.get("lotteryId");
        const lottery = lotteryId
            ? await transaction.get(
                db.collection("lotteries").doc(lotteryId)
            )
            : null;

        const today = reservationLocalDate(
            new Date(),
            lottery?.get("timeZone")
        );

        if (!campsite.exists ||
            campsite.get("ownerId") !== uid ||
            campsite.get("removed") === true ||
            reservation.get("status") !== "CONFIRMED" ||
            typeof checkout !== "string" ||
            checkout <= today ||
            !recipientId) {
            throw new HttpsError(
                "failed-precondition",
                "An active reservation at your campsite is required."
            );
        }

        transaction.set(db.collection("messages").doc(), {
            senderId: uid,
            recipientId,
            reservationId,
            campsiteId,
            content: content.trim(),
            createdAt: FieldValue.serverTimestamp()
        });

        return { success: true };
    });
});

function reservationLocalDate(now, timeZone) {
    let formatter;

    try {
        formatter = new Intl.DateTimeFormat("en-CA", {
            timeZone: timeZone || "UTC",
            year: "numeric",
            month: "2-digit",
            day: "2-digit"
        });
    } catch {
        formatter = new Intl.DateTimeFormat("en-CA", {
            timeZone: "UTC",
            year: "numeric",
            month: "2-digit",
            day: "2-digit"
        });
    }

    const parts = Object.fromEntries(
        formatter.formatToParts(now)
            .map(part => [part.type, part.value])
    );

    return `${parts.year}-${parts.month}-${parts.day}`;
}

exports.reservationLocalDate = reservationLocalDate;

/**
 * US 01.14.01
 * Allows an entrant to message the owner of a campsite they reserved.
 * The reservation and both user roles are checked on the server so a caller
 * cannot choose another entrant's reservation or an arbitrary recipient.
 */
exports.sendEntrantReservationMessage = onCall(async (request) => {
    const uid = request.auth?.uid;

    if (!uid) {
        throw new HttpsError("unauthenticated", "Sign in required.");
    }

    const { reservationId, content } = request.data || {};

    if (typeof reservationId !== "string" ||
        !reservationId ||
        reservationId.includes("/") ||
        typeof content !== "string" ||
        !content.trim() ||
        content.length > 4000) {
        throw new HttpsError("invalid-argument", "Invalid message.");
    }

    const db = getFirestore();

    return db.runTransaction(async (transaction) => {
        const entrantRef = db.collection("users").doc(uid);
        const reservationRef = db.collection("reservations").doc(reservationId);
        const [entrant, reservation] = await Promise.all([
            transaction.get(entrantRef),
            transaction.get(reservationRef)
        ]);

        if (!entrant.exists ||
            entrant.get("isEntrant") !== true ||
            entrant.get("removed") === true ||
            !reservation.exists ||
            reservation.get("entrantId") !== uid) {
            throw new HttpsError("permission-denied", "This reservation is not yours.");
        }

        if (reservation.get("status") !== "CONFIRMED") {
            throw new HttpsError(
                "failed-precondition",
                "A confirmed reservation is required."
            );
        }

        const campsiteId = reservation.get("campsiteId");
        if (typeof campsiteId !== "string" || !campsiteId) {
            throw new HttpsError("failed-precondition", "The reservation has no campsite.");
        }

        const campsite = await transaction.get(
            db.collection("campsites").doc(campsiteId)
        );
        const ownerId = campsite.get("ownerId");

        if (!campsite.exists ||
            campsite.get("removed") === true ||
            typeof ownerId !== "string" ||
            !ownerId) {
            throw new HttpsError("failed-precondition", "The campsite owner is unavailable.");
        }

        const owner = await transaction.get(db.collection("users").doc(ownerId));
        if (!owner.exists ||
            owner.get("isOwner") !== true ||
            owner.get("removed") === true) {
            throw new HttpsError("failed-precondition", "The campsite owner is unavailable.");
        }

        transaction.set(db.collection("messages").doc(), {
            senderId: uid,
            senderName: entrant.get("name") || reservation.get("entrantDisplayName") || "Entrant",
            recipientId: ownerId,
            recipientName: owner.get("name") || "Campsite owner",
            reservationId,
            campsiteId,
            campsiteName: campsite.get("name") || "Campsite",
            content: content.trim(),
            createdAt: FieldValue.serverTimestamp()
        });

        return { success: true };
    });
});
