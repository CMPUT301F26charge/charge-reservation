const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");

const db = getFirestore();

async function requireAdmin(request) {
    const uid = request.auth && request.auth.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Please sign in first.");
    const profile = await db.collection("users").doc(uid).get();
    if (!profile.exists || profile.get("isAdmin") !== true || profile.get("removed") === true) {
        throw new HttpsError("permission-denied", "Administrator access required.");
    }
    return uid;
}

function dateOnly(value) {
    if (!value) return null;
    if (typeof value === "string") return value.slice(0, 10);
    if (value && typeof value.toDate === "function") return value.toDate().toISOString().slice(0, 10);
    return null;
}

function nightsBetween(start, end) {
    const days = [];
    const cursor = new Date(`${start}T00:00:00.000Z`);
    const finish = new Date(`${end}T00:00:00.000Z`);
    while (cursor < finish) {
        days.push(cursor.toISOString().slice(0, 10));
        cursor.setUTCDate(cursor.getUTCDate() + 1);
    }
    return days;
}

async function cancelReservation(doc, reason) {
    const data = doc.data();
    const today = new Date().toISOString().slice(0, 10);
    const checkIn = dateOnly(data.checkInDate);
    const checkOut = dateOnly(data.checkOutDate);
    const guests = Number(data.guestCount);
    if (data.status !== "CONFIRMED" || !checkOut || checkOut <= today) return null;
    if (!checkIn || !Number.isInteger(guests) || guests <= 0) {
        throw new HttpsError("failed-precondition", `Reservation ${doc.id} has invalid dates or guest count.`);
    }

    const dates = nightsBetween(checkIn, checkOut).filter(date => date >= today);
    const campsiteRef = db.collection("campsites").doc(data.campsiteId);
    const dayRefs = dates.map(date => campsiteRef.collection("availability").doc(date));

    return db.runTransaction(async tx => {
        const snapshots = await tx.getAll(doc.ref, ...dayRefs);
        const current = snapshots[0];
        if (!current.exists || current.get("status") !== "CONFIRMED") return null;

        snapshots.slice(1).forEach((day, index) => {
            if (!day.exists || Number(day.get("bookedGuests") || 0) < guests) {
                throw new HttpsError("failed-precondition", `Availability is inconsistent for reservation ${doc.id} on ${dates[index]}.`);
            }
        });

        dayRefs.forEach(ref => tx.update(ref, { bookedGuests: FieldValue.increment(-guests) }));
        tx.update(doc.ref, {
            status: "CANCELLED",
            statusChangedAt: FieldValue.serverTimestamp(),
            statusChangeReason: reason
        });
        return {
            entrantId: current.get("entrantId"),
            campsiteId: current.get("campsiteId"),
            lotteryId: current.get("lotteryId"),
            reservationId: doc.id
        };
    });
}

async function notifyRecipient(recipientId, details, content) {
    if (!recipientId) return;
    const profile = await db.collection("users").doc(recipientId).get();
    const enabled = profile.exists && profile.get("notificationEnabled") !== false;
    await db.collection("notifications").add({
        recipientId,
        senderId: null,
        type: "SYSTEM",
        content,
        lotteryId: details.lotteryId || null,
        reservationId: details.reservationId || null,
        campsiteId: details.campsiteId || null,
        sendStatus: enabled ? "SENT" : "SKIPPED",
        createdAt: FieldValue.serverTimestamp(),
        announcementId: null
    });
}

async function cancelCampsiteReservations(campsiteId, excludedUserId = null) {
    const snapshot = await db.collection("reservations")
        .where("campsiteId", "==", campsiteId)
        .where("status", "==", "CONFIRMED").get();

    for (const doc of snapshot.docs) {
        const result = await cancelReservation(doc, "Cancelled by administrator: campsite removed");
        if (result && result.entrantId !== excludedUserId) {
            await notifyRecipient(
                result.entrantId,
                result,
                `Your reservation ${result.reservationId} was cancelled because the campsite is no longer available.`
            );
        }
    }
}

async function removeCampsiteInternal(campsiteId, excludedUserId = null) {
    const campsiteRef = db.collection("campsites").doc(campsiteId);
    const campsite = await campsiteRef.get();
    if (!campsite.exists) throw new HttpsError("not-found", "Campsite not found.");

    await campsiteRef.update({ removed: true, removedAt: FieldValue.serverTimestamp() });
    await cancelCampsiteReservations(campsiteId, excludedUserId);

    const lotteries = await db.collection("lotteries")
        .where("campsiteIds", "array-contains", campsiteId).get();

    for (const lotteryDoc of lotteries.docs) {
        let empty = false;
        await db.runTransaction(async tx => {
            const current = await tx.get(lotteryDoc.ref);
            if (!current.exists) return;
            const ids = Array.isArray(current.get("campsiteIds")) ? current.get("campsiteIds") : [];
            const remaining = ids.filter(id => id !== campsiteId);
            empty = remaining.length === 0;
            tx.update(lotteryDoc.ref, {
                campsiteIds: remaining,
                removed: empty,
                ...(empty ? { waitlistCount: 0, removedAt: FieldValue.serverTimestamp() } : {})
            });
        });

        if (empty) {
            const entries = await db.collection("lotteryParticipations")
                .where("lotteryId", "==", lotteryDoc.id).get();
            const batch = db.batch();
            entries.docs.forEach(entry => {
                if (["WAITING", "INVITED"].includes(entry.get("status"))) {
                    batch.update(entry.ref, { status: "CANCELLED" });
                }
            });
            if (!entries.empty) await batch.commit();
        }
    }
}

exports.adminRemoveCampsite = onCall(async request => {
    await requireAdmin(request);
    const id = request.data && request.data.campsiteId;
    if (typeof id !== "string" || !id.trim()) {
        throw new HttpsError("invalid-argument", "A campsite ID is required.");
    }
    await removeCampsiteInternal(id);
    return { success: true, campsiteId: id };
});

exports.adminRemoveProfile = onCall(async request => {
    const adminId = await requireAdmin(request);
    const userId = request.data && request.data.userId;
    if (typeof userId !== "string" || !userId.trim()) {
        throw new HttpsError("invalid-argument", "A user ID is required.");
    }
    if (userId === adminId) throw new HttpsError("failed-precondition", "You cannot remove your own admin profile.");

    const profileRef = db.collection("users").doc(userId);
    const profile = await profileRef.get();
    if (!profile.exists) throw new HttpsError("not-found", "Profile not found.");
    if (profile.get("removed") === true) return { success: true, alreadyRemoved: true };

    await profileRef.update({
        removed: true, isEntrant: false, isOwner: false, isAdmin: false,
        removedAt: FieldValue.serverTimestamp()
    });

    const ownReservations = await db.collection("reservations")
        .where("entrantId", "==", userId).where("status", "==", "CONFIRMED").get();
    for (const doc of ownReservations.docs) {
        await cancelReservation(doc, "Cancelled by administrator: entrant profile removed");
    }

    const participations = await db.collection("lotteryParticipations")
        .where("entrantId", "==", userId).get();
    const waitingByLottery = new Map();
    const participationBatch = db.batch();
    participations.docs.forEach(doc => {
        const status = doc.get("status");
        if (status === "WAITING") {
            participationBatch.update(doc.ref, { status: "WITHDRAWN" });
            const lotteryId = doc.get("lotteryId");
            waitingByLottery.set(lotteryId, (waitingByLottery.get(lotteryId) || 0) + 1);
        } else if (status === "INVITED") {
            participationBatch.update(doc.ref, { status: "CANCELLED" });
        }
    });
    if (!participations.empty) await participationBatch.commit();

    for (const [lotteryId, count] of waitingByLottery.entries()) {
        const ref = db.collection("lotteries").doc(lotteryId);
        await db.runTransaction(async tx => {
            const lottery = await tx.get(ref);
            if (lottery.exists) {
                tx.update(ref, { waitlistCount: Math.max(0, Number(lottery.get("waitlistCount") || 0) - count) });
            }
        });
    }

    const ownedCampsites = await db.collection("campsites")
        .where("ownerId", "==", userId).get();
    for (const campsite of ownedCampsites.docs) {
        await removeCampsiteInternal(campsite.id, userId);
    }

    const ownedLotteries = await db.collection("lotteries")
        .where("ownerId", "==", userId).get();
    for (const lottery of ownedLotteries.docs) {
        await lottery.ref.update({
            removed: true, campsiteIds: [], waitlistCount: 0,
            removedAt: FieldValue.serverTimestamp()
        });
        const lotteryEntries = await db.collection("lotteryParticipations")
            .where("lotteryId", "==", lottery.id).get();
        const entryBatch = db.batch();
        lotteryEntries.docs.forEach(entry => {
            if (["WAITING", "INVITED"].includes(entry.get("status"))) {
                entryBatch.update(entry.ref, { status: "CANCELLED" });
            }
        });
        if (!lotteryEntries.empty) await entryBatch.commit();
    }

    try {
        await getAuth().updateUser(userId, { disabled: true });
        await getAuth().revokeRefreshTokens(userId);
    } catch (error) {
        console.warn("Could not disable removed user's Auth account:", userId, error);
    }

    return { success: true, userId };
});
