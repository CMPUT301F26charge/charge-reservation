const { HttpsError } = require("firebase-functions/v2/https");

/**
 * Verifies that the authenticated caller is an active administrator.
 */
async function requireAdministrator(transaction, db, uid) {
    if (!uid) {
        throw new HttpsError(
            "unauthenticated",
            "Authentication is required."
        );
    }

    const profile = await transaction.get(
        db.collection("users").doc(uid)
    );

    if (
        !profile.exists ||
        profile.get("isAdmin") !== true ||
        profile.get("removed") === true
    ) {
        throw new HttpsError(
            "permission-denied",
            "Administrator access is required."
        );
    }
}

module.exports = { requireAdministrator };
