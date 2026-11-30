const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { getFirestore } = require("firebase-admin/firestore");

/** US 03.12.01: read retained message records and current removal status, admin only. */
exports.listAdminMessageLogs = onCall(async request => {
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");
    const db = getFirestore();
    const caller = await db.collection("users").doc(uid).get();
    if (!caller.exists || caller.get("isAdmin") !== true || caller.get("removed") === true) {
        throw new HttpsError("permission-denied", "Administrator access required.");
    }
    const cursor = request.data?.cursor;
    if (cursor != null && (typeof cursor !== "string" || !cursor || cursor.includes("/"))) {
        throw new HttpsError("invalid-argument", "Invalid cursor.");
    }
    // Page by document ID to include older records even if a timestamp is missing.
    let query = db.collection("messages").orderBy("__name__").limit(50);
    if (cursor) query = query.startAfter(cursor);
    const snapshot = await query.get();
    const refs = new Map();
    function ref(collection, id) {
        if (typeof id !== "string" || !id || id.includes("/")) return null;
        const key = `${collection}/${id}`;
        if (!refs.has(key)) refs.set(key, db.doc(key));
        return key;
    }
    const rows = snapshot.docs.map(doc => {
        const m = doc.data();
        return { doc, m, sender: ref("users", m.senderId), recipient: ref("users", m.recipientId), campsite: ref("campsites", m.campsiteId) };
    });
    const related = new Map();
    if (refs.size) {
        const docs = await db.getAll(...refs.values());
        for (const doc of docs) related.set(doc.ref.path, doc);
    }
    function label(key, id, savedName, kind) {
        const doc = related.get(key);
        const name = savedName || (doc?.exists ? doc.get("name") : null) || id || "Unknown";
        const status = !key ? `${kind} unknown` : !doc?.exists ? `${kind} unavailable (missing record)` : doc.get("removed") === true ? `Removed ${kind}` : null;
        return { name: String(name), status };
    }
    return {
        messages: rows.map(({doc,m,sender,recipient,campsite}) => ({
            id: doc.id, senderId: m.senderId || "", recipientId: m.recipientId || "",
            reservationId: m.reservationId || "", campsiteId: m.campsiteId || "",
            sender: label(sender,m.senderId,m.senderName,"profile"),
            recipient: label(recipient,m.recipientId,m.recipientName,"profile"),
            campsite: label(campsite,m.campsiteId,m.campsiteName,"campsite"),
            content: typeof m.content === "string" ? m.content : "",
            sentAt: m.createdAt?.toDate ? m.createdAt.toDate().toISOString() : "Unknown time"
        })),
        nextCursor: snapshot.size === 50 ? snapshot.docs[snapshot.size-1].id : null
    };
});
