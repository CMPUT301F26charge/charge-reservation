
const { setGlobalOptions } = require("firebase-functions");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { initializeApp, getApps } = require("firebase-admin/app");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");
const logger = require("firebase-functions/logger");

const { drawClosedLottery } = require("./lotteryDraw");

if (getApps().length === 0) {
    initializeApp();
}

setGlobalOptions({
    maxInstances: 1
});

/**
 * US 02.05.01
 *
 * Automatically draws lotteries after registration closes.
 * Runs every minute, even when the Android application is closed.
 */
exports.runAutomaticLotteryDraws = onSchedule(
    {
        schedule: "every 1 minutes",
        timeZone: "UTC",
        maxInstances: 1
    },
    async () => {
        const db = getFirestore();

        // Retrieve lotteries whose draw has not completed.
        const snapshot = await db
            .collection("lotteries")
            .where("drawCompletedAt", "==", null)
            .get();

        const now = Date.now();
        let attempted = 0;

        for (const lotteryDoc of snapshot.docs) {

            if (attempted >= 50) {
                break;
            }

            const lottery = lotteryDoc.data();
            const closingTime = lottery.registrationEndAt;

            if (
                !closingTime ||
                typeof closingTime.toDate !== "function"
            ) {
                logger.warn(
                    "Invalid registration closing time:",
                    lotteryDoc.id
                );
                continue;
            }

            // Skip lotteries whose registration is still open.
            if (closingTime.toDate().getTime() > now) {
                continue;
            }

            attempted++;

            try {
                const result = await drawClosedLottery(
                    db,
                    lotteryDoc.id
                );

                logger.info(
                    "Automatic lottery draw result:",
                    result
                );

            } catch (error) {
                logger.error(
                    "Automatic lottery draw failed:",
                    lotteryDoc.id,
                    error
                );
            }
        }
    }
);

exports.removeOwnerPrivileges = require('./ownerPrivileges').removeOwnerPrivileges;

/**
 * Sends one in-app alert when an owner rejects a confirmed reservation.
 * Reads the entrant's current preference before creating the alert.
 */
exports.sendReservationRejectionNotification = onDocumentUpdated(
    {
        document: "reservations/{reservationId}",
        region: "us-central1",
        retry: true
    },
    async (event) => {
        if (!event.data) return;

        const { before, after } = event.data;
        if (before.get("status") !== "CONFIRMED" ||
            after.get("status") !== "REJECTED") {
            return;
        }

        const entrantId = before.get("entrantId");
        if (typeof entrantId !== "string" || entrantId.length === 0) return;

        const { reservationId } = event.params;
        const db = getFirestore();
        const profileRef = db.collection("users").doc(entrantId);
        const notificationRef = db.collection("notifications")
            .doc(`reservation-rejected-${reservationId}`);

        await db.runTransaction(async (transaction) => {
            // A Firestore event can be delivered more than once.
            const existing = await transaction.get(notificationRef);
            if (existing.exists) return;

            const profile = await transaction.get(profileRef);
            if (!profile.exists ||
                profile.get("removed") === true ||
                profile.get("notificationEnabled") === false) {
                return;
            }

            transaction.create(notificationRef, {
                recipientId: entrantId,
                senderId: null,
                type: "SYSTEM",
                content: "The campsite owner rejected your reservation. " +
                    "Open Bookings and select View Cancelled Reservations for details.",
                createdAt: FieldValue.serverTimestamp(),
                lotteryId: null,
                reservationId,
                campsiteId: before.get("campsiteId") || null,
                sendStatus: "SENT"
            });
        });
    }
);
exports.moderateReview = require('./reviewModeration').moderateReview;
exports.adminRemoveCampsite = require('./adminRemoval').adminRemoveCampsite;
exports.adminRemoveProfile = require('./adminRemoval').adminRemoveProfile;
exports.sendReservationMessage = require('./reservationMessages').sendReservationMessage;
exports.sendEntrantReservationMessage = require('./reservationMessages').sendEntrantReservationMessage;
exports.listAdminMessageLogs = require('./adminMessageLogs').listAdminMessageLogs;
