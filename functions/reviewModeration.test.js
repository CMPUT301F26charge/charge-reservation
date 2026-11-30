// User stories:
//   US 03.09.01 (#93) - As an admin, I want to remove campsite ratings that violate app policy.
//   US 03.10.01 (#94) - As an admin, I want to remove campsite reviews that violate app policy.
// Combined because both use the same moderateReview Cloud Function.
// The app side is covered by RemoveRatingsAndReviewsTest.kt.
// Run with: node --test reviewModeration.test.js
const test = require("node:test");
const assert = require("node:assert/strict");
const {
    moderateReviewTransaction
} = require("./reviewModeration");

function createFakeFirestore() {
    const records = new Map([
        ["users/admin", { isAdmin: true }],
        ["users/entrant", { isAdmin: false }],
        ["users/removed", { isAdmin: true, removed: true }],
        ["campsites/site", {
            ratingCount: 3,
            ratingTotal: 12,
            averageRating: 4
        }],
        ["ratings/site_a", {
            campsiteId: "site",
            score: 5,
            text: "Excellent campsite"
        }],
        ["ratings/site_b", {
            campsiteId: "site",
            score: 4,
            text: "Good campsite"
        }],
        ["ratings/site_c", {
            campsiteId: "site",
            score: 3,
            text: "Average campsite"
        }],
        ["ratings/other_a", {
            campsiteId: "other",
            score: 1
        }]
    ]);

    const committed = [];

    function snapshot(path) {
        return {
            id: path.split("/").pop(),
            exists: records.has(path),
            get: field => records.get(path)?.[field]
        };
    }

    const db = {
        collection(name) {
            return {
                doc(id) {
                    return {
                        id,
                        path: `${name}/${id}`
                    };
                },
                where(field, operator, value) {
                    return { name, field, operator, value };
                }
            };
        },

        async runTransaction(callback) {
            const writes = [];

            const transaction = {
                async get(ref) {
                    assert.equal(writes.length, 0);

                    if (ref.path) {
                        return snapshot(ref.path);
                    }

                    return {
                        docs: [...records.keys()]
                            .filter(path =>
                                path.startsWith(`${ref.name}/`)
                            )
                            .map(snapshot)
                            .filter(doc =>
                                doc.get(ref.field) === ref.value
                            )
                    };
                },

                update(ref, data) {
                    writes.push({
                        type: "update",
                        path: ref.path,
                        data
                    });
                },

                delete(ref) {
                    writes.push({
                        type: "delete",
                        path: ref.path
                    });
                }
            };

            const result = await callback(transaction);

            for (const write of writes) {
                if (
                    write.type === "update" &&
                    !records.has(write.path)
                ) {
                    throw new Error("Document does not exist");
                }
            }

            for (const write of writes) {
                if (write.type === "delete") {
                    records.delete(write.path);
                } else {
                    Object.assign(
                        records.get(write.path),
                        write.data
                    );
                }
            }

            committed.push(...writes);
            return result;
        }
    };

    return { db, records, committed };
}

function request(action, raterId = "a", uid = "admin") {
    return {
        auth: { uid },
        data: {
            campsiteId: "site",
            raterId,
            action
        }
    };
}

test("removing a rating recalculates the campsite average", async () => {
    const fake = createFakeFirestore();

    await moderateReviewTransaction(
        fake.db, request("removeRating")
    );

    assert.equal(fake.records.has("ratings/site_a"), false);

    assert.deepEqual(fake.records.get("campsites/site"), {
        ratingCount: 2,
        ratingTotal: 7,
        averageRating: 3.5
    });

    assert.equal(fake.records.has("ratings/other_a"), true);
});

test("removing a written review preserves its star rating", async () => {
    const fake = createFakeFirestore();

    await moderateReviewTransaction(
        fake.db, request("removeReview")
    );

    assert.equal(fake.records.get("ratings/site_a").text, null);
    assert.equal(fake.records.get("ratings/site_a").score, 5);

    assert.deepEqual(fake.records.get("campsites/site"), {
        ratingCount: 3,
        ratingTotal: 12,
        averageRating: 4
    });
});

test("removing the last rating clears the campsite average", async () => {
    const fake = createFakeFirestore();

    for (const id of ["a", "b", "c"]) {
        await moderateReviewTransaction(
            fake.db, request("removeRating", id)
        );
    }

    assert.deepEqual(fake.records.get("campsites/site"), {
        ratingCount: 0,
        ratingTotal: 0,
        averageRating: null
    });
});

test("invalid scores are excluded from recalculation", async () => {
    const fake = createFakeFirestore();

    fake.records.set("ratings/site_invalid", {
        campsiteId: "site",
        score: 9
    });

    await moderateReviewTransaction(
        fake.db, request("removeRating")
    );

    assert.equal(
        fake.records.get("campsites/site").averageRating,
        3.5
    );
});

test("entrants cannot moderate ratings", async () => {
    const fake = createFakeFirestore();

    await assert.rejects(
        moderateReviewTransaction(
            fake.db, request("removeRating", "a", "entrant")
        ),
        { code: "permission-denied" }
    );

    assert.equal(fake.committed.length, 0);
});

test("removed administrators cannot moderate ratings", async () => {
    const fake = createFakeFirestore();

    await assert.rejects(
        moderateReviewTransaction(
            fake.db, request("removeReview", "a", "removed")
        ),
        { code: "permission-denied" }
    );

    assert.equal(fake.committed.length, 0);
});

test("missing ratings return an error without changes", async () => {
    const fake = createFakeFirestore();

    await assert.rejects(
        moderateReviewTransaction(
            fake.db, request("removeRating", "missing")
        ),
        { code: "not-found" }
    );

    assert.equal(fake.committed.length, 0);
});

test("invalid moderation actions are rejected", async () => {
    const fake = createFakeFirestore();

    await assert.rejects(
        moderateReviewTransaction(
            fake.db, request("invalidAction")
        ),
        { code: "invalid-argument" }
    );

    assert.equal(fake.committed.length, 0);
});

test("failed campsite update preserves the original rating", async () => {
    const fake = createFakeFirestore();

    fake.records.delete("campsites/site");

    await assert.rejects(
        moderateReviewTransaction(
            fake.db, request("removeRating")
        )
    );

    assert.equal(fake.records.has("ratings/site_a"), true);
    assert.equal(fake.committed.length, 0);
});