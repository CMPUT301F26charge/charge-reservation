// User story: US 03.07.01 (#57) - As an admin, I want to remove campsite owners that violate app policy.
// The app side is covered by RemoveCampsiteOwnersTest.kt.
// Run with: node --test ownerPrivileges.test.js
const test = require("node:test");
const assert = require("node:assert/strict");
const {
    removeOwnerPrivilegesTransaction
} = require("./ownerPrivileges");

function createFakeFirestore() {
    const records = new Map([
        ["users/admin", { isAdmin: true }],
        ["users/owner", { isOwner: true, isEntrant: true }],
        ["users/other", { isOwner: true }],
        ["campsites/site", { ownerId: "owner" }],
        ["campsites/other", { ownerId: "other" }],
        ["lotteries/lottery", {
            ownerId: "owner",
            campsiteIds: ["site"],
            timeZone: "America/Edmonton"
        }],
        ["reservations/reservation", {
            campsiteId: "site",
            lotteryId: "lottery",
            status: "CONFIRMED",
            checkInDate: "2099-01-01",
            checkOutDate: "2099-01-03",
            guestCount: 3
        }],
        ["reservations/unrelated", {
            campsiteId: "other",
            status: "CONFIRMED"
        }],
        ["campsites/site/availability/2099-01-01", {
            bookedGuests: 7
        }],
        ["campsites/site/availability/2099-01-02", {
            bookedGuests: 5
        }],
        ["campsites/site/availability/2099-01-03", {
            bookedGuests: 4
        }]
    ]);

    const queries = [];
    const reads = [];
    const committed = [];

    function collection(path) {
        return {
            doc(id) {
                const fullPath = `${path}/${id}`;
                return {
                    id,
                    path: fullPath,
                    collection: name =>
                        collection(`${fullPath}/${name}`)
                };
            },
            where(field, operator, value) {
                return { path, field, operator, value, query: true };
            }
        };
    }

    function snapshot(path) {
        const data = records.get(path);
        const id = path.split("/").pop();

        return {
            id,
            ref: { id, path },
            exists: records.has(path),
            get: field => data?.[field],
            data: () => ({ ...data })
        };
    }

    const db = {
        collection,

        async runTransaction(callback) {
            const writes = [];

            const transaction = {
                async get(ref) {
                    assert.equal(writes.length, 0);

                    if (!ref.query) {
                        reads.push(ref.path);
                        return snapshot(ref.path);
                    }

                    queries.push(ref);

                    const docs = [...records.keys()]
                        .filter(path =>
                            path.startsWith(`${ref.path}/`) &&
                            path.split("/").length ===
                                ref.path.split("/").length + 1
                        )
                        .map(snapshot)
                        .filter(doc => {
                            const value = doc.get(ref.field);

                            return ref.operator === "array-contains"
                                ? Array.isArray(value) &&
                                    value.includes(ref.value)
                                : value === ref.value;
                        });

                    return { docs, size: docs.length };
                },

                update(ref, data) {
                    writes.push({ path: ref.path, data });
                }
            };

            const result = await callback(transaction);

            for (const write of writes) {
                const record = records.get(write.path);

                for (const [key, value] of Object.entries(write.data)) {
                    if (typeof value?.operand === "number") {
                        record[key] += value.operand;
                    } else {
                        record[key] = value;
                    }
                }
            }

            committed.push(...writes);
            return result;
        }
    };

    return { db, records, queries, reads, committed };
}

const request = {
    auth: { uid: "admin" },
    data: { ownerId: "owner" }
};

test("owner removal restores reserved nights and preserves entrant access", async () => {
    const fake = createFakeFirestore();

    await removeOwnerPrivilegesTransaction(fake.db, request);

    assert.equal(fake.records.get("users/owner").isOwner, false);
    assert.equal(fake.records.get("users/owner").isEntrant, true);
    assert.equal(fake.records.get("campsites/site").removed, true);

    assert.equal(
        fake.records.get("reservations/reservation").status,
        "CANCELLED"
    );

    assert.equal(
        fake.records.get("campsites/site/availability/2099-01-01").bookedGuests,
        4
    );

    assert.equal(
        fake.records.get("campsites/site/availability/2099-01-02").bookedGuests,
        2
    );

    assert.equal(
        fake.records.get("campsites/site/availability/2099-01-03").bookedGuests,
        4
    );

    assert.equal(
        fake.records.get("reservations/unrelated").status,
        "CONFIRMED"
    );
});

test("owner removal uses targeted lottery and reservation queries", async () => {
    const fake = createFakeFirestore();

    await removeOwnerPrivilegesTransaction(fake.db, request);

    assert.ok(fake.queries.some(q =>
        q.path === "lotteries" && q.field === "ownerId"
    ));

    assert.ok(fake.queries.some(q =>
        q.path === "lotteries" && q.field === "campsiteIds"
    ));

    assert.ok(fake.queries.some(q =>
        q.path === "reservations" && q.field === "campsiteId"
    ));
});

test("non-administrator cannot remove owner privileges", async () => {
    const fake = createFakeFirestore();

    await assert.rejects(
        removeOwnerPrivilegesTransaction(fake.db, {
            ...request,
            auth: { uid: "other" }
        }),
        { code: "permission-denied" }
    );

    assert.equal(fake.committed.length, 0);
});

test("inconsistent availability prevents all changes", async () => {
    const fake = createFakeFirestore();

    fake.records.get(
        "campsites/site/availability/2099-01-01"
    ).bookedGuests = 1;

    await assert.rejects(
        removeOwnerPrivilegesTransaction(fake.db, request),
        { code: "failed-precondition" }
    );

    assert.equal(fake.committed.length, 0);
    assert.equal(fake.records.get("users/owner").isOwner, true);
});

test("oversized transaction fails before reading availability", async () => {
    const fake = createFakeFirestore();

    for (let i = 0; i < 501; i++) {
        fake.records.set(`campsites/extra-${i}`, {
            ownerId: "owner"
        });
    }

    await assert.rejects(
        removeOwnerPrivilegesTransaction(fake.db, request),
        { code: "resource-exhausted" }
    );

    assert.equal(fake.committed.length, 0);
    assert.equal(
        fake.reads.some(path => path.includes("/availability/")),
        false
    );
});