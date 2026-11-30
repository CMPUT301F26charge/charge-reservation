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
