const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { requireAdministrator } = require("./adminAuthorization");

/**
 * Revokes owner privileges while preserving entrant access
 * and historical records.
 */
async function removeOwnerPrivileges(db, request) {
    const adminId = request.auth?.uid;
    const ownerId = request.data?.ownerId;

    if (typeof ownerId !== "string" || !ownerId.trim() || ownerId.includes("/")) {
        throw new HttpsError("invalid-argument", "Invalid owner ID.");
    }

    return db.runTransaction(async (transaction) => {
        await requireAdministrator(transaction, db, adminId);

        const ownerRef = db.collection("users").doc(ownerId);
        const owner = await transaction.get(ownerRef);

        if (!owner.exists ||
            owner.get("removed") === true ||
            owner.get("isOwner") !== true) {
            throw new HttpsError(
                "failed-precondition",
                "This profile is not an active owner."
            );
        }

        const campsites = await transaction.get(
            db.collection("campsites").where("ownerId", "==", ownerId)
        );

        const lotteryDocs = new Map();

        const ownedLotteries = await transaction.get(
            db.collection("lotteries").where("ownerId", "==", ownerId)
        );

        for (const doc of ownedLotteries.docs) {
            lotteryDocs.set(doc.id, doc);
        }

        for (const campsite of campsites.docs) {
            const matches = await transaction.get(
                db.collection("lotteries")
                    .where("campsiteIds", "array-contains", campsite.id)
            );

            for (const doc of matches.docs) {
                lotteryDocs.set(doc.id, doc);
            }
        }

        const lotteries = { docs: [...lotteryDocs.values()] };

        const campsiteIds = new Set(campsites.docs.map(doc => doc.id));
        const affectedLotteryIds = new Set();
        const lotteryUpdates = [];

        for (const lottery of lotteries.docs) {
            const data = lottery.data();
            const ids = data.campsiteIds || [];

            if (data.ownerId === ownerId) {
                affectedLotteryIds.add(lottery.id);
                lotteryUpdates.push({
                    ref: lottery.ref,
                    data: {
                        campsiteIds: [],
                        contributedCampsiteIds: [],
                        removed: true,
                        registrationEndAt: new Date(0),
                        drawCompletedAt: data.drawCompletedAt || new Date()
                    }
                });
            } else if (ids.some(id => campsiteIds.has(id))) {
                const remaining = ids.filter(id => !campsiteIds.has(id));
                const update = {
                    campsiteIds: remaining,
                    contributedCampsiteIds:
                        (data.contributedCampsiteIds || [])
                            .filter(id => !campsiteIds.has(id))
                };

                if (remaining.length === 0) {
                    affectedLotteryIds.add(lottery.id);
                    update.removed = true;
                    update.registrationEndAt = new Date(0);
                    update.drawCompletedAt = data.drawCompletedAt || new Date();
                }

                lotteryUpdates.push({
                    ref: lottery.ref,
                    data: update
                });
            }
        }

        const reservationDocs = new Map();

        for (const [field, ids] of [
            ["campsiteId", campsiteIds],
            ["lotteryId", affectedLotteryIds]
        ]) {
            for (const id of ids) {
                const matches = await transaction.get(
                    db.collection("reservations").where(field, "==", id)
                );

                for (const doc of matches.docs) {
                    if (doc.get("status") === "CONFIRMED") {
                        reservationDocs.set(doc.id, doc);
                    }
                }
            }
        }

        const reservations = { docs: [...reservationDocs.values()] };

        const cancellations = [];
        const availabilityChanges = new Map();

        for (const reservation of reservations.docs) {
            const data = reservation.data();

            if (!campsiteIds.has(data.campsiteId) &&
                !affectedLotteryIds.has(data.lotteryId)) {
                continue;
            }

            let lottery = lotteryDocs.get(data.lotteryId);

            if (!lottery && data.lotteryId) {
                lottery = await transaction.get(
                    db.collection("lotteries").doc(data.lotteryId)
                );
                lotteryDocs.set(data.lotteryId, lottery);
            }

            const zone = lottery?.get("timeZone") || "UTC";

            const parts = new Intl.DateTimeFormat("en-CA", {
                timeZone: zone,
                year: "numeric",
                month: "2-digit",
                day: "2-digit"
            }).formatToParts(new Date());

            const part = type =>
                parts.find(p => p.type === type).value;

            const today =
                `${part("year")}-${part("month")}-${part("day")}`;

            const dateString = value =>
                typeof value === "string"
                    ? value
                    : value?.toDate?.().toISOString().slice(0, 10);

            const checkIn = dateString(data.checkInDate);
            const checkOut = dateString(data.checkOutDate);

            if (!checkIn || checkIn <= today) continue;

            if (!checkOut || checkOut <= checkIn ||
                !Number.isInteger(data.guestCount) ||
                data.guestCount <= 0) {
                throw new HttpsError(
                    "failed-precondition",
                    "Invalid reservation data."
                );
            }

            cancellations.push(reservation.ref);

            const day = new Date(checkIn + "T00:00:00Z");
            const end = new Date(checkOut + "T00:00:00Z");

            while (day < end) {
                const date = day.toISOString().slice(0, 10);

                const ref = db.collection("campsites")
                    .doc(data.campsiteId)
                    .collection("availability")
                    .doc(date);

                const previous = availabilityChanges.get(ref.path);

                availabilityChanges.set(ref.path, {
                    ref,
                    guests: (previous?.guests || 0) + data.guestCount
                });

                day.setUTCDate(day.getUTCDate() + 1);
            }
        }

        const writeCount = 1 + campsites.size +
            lotteryUpdates.length + cancellations.length +
            availabilityChanges.size;

        if (writeCount > 500) {
            throw new HttpsError(
                "resource-exhausted",
                "Too many affected records for one transaction."
            );
        }

        // Complete all reads before performing transaction writes.
        for (const change of availabilityChanges.values()) {
            const snapshot = await transaction.get(change.ref);

            if (!snapshot.exists ||
                !Number.isInteger(snapshot.get("bookedGuests")) ||
                snapshot.get("bookedGuests") < change.guests) {
                throw new HttpsError(
                    "failed-precondition",
                    "Reservation availability is inconsistent."
                );
            }
        }



        transaction.update(ownerRef, {
            isOwner: false,
            ownerPrivilegesRemovedAt: FieldValue.serverTimestamp()
        });

        for (const campsite of campsites.docs) {
            transaction.update(campsite.ref, {
                removed: true
            });
        }

        for (const update of lotteryUpdates) {
            transaction.update(update.ref, update.data);
        }

        for (const reservation of cancellations) {
            transaction.update(reservation, {
                status: "CANCELLED",
                statusChangedAt: FieldValue.serverTimestamp(),
                statusChangeReason:
                    "Campsite owner privileges removed by administrator."
            });
        }

        for (const change of availabilityChanges.values()) {
            transaction.update(change.ref, {
                bookedGuests: FieldValue.increment(-change.guests)
            });
        }

        return {
            success: true,
            campsitesRemoved: campsites.size,
            reservationsCancelled: cancellations.length
        };
    });
}

exports.removeOwnerPrivileges = onCall(
    request => removeOwnerPrivileges(getFirestore(), request)
);

exports.removeOwnerPrivilegesTransaction = removeOwnerPrivileges;