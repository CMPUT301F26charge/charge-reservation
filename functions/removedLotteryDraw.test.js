// User stories (server side):
//   US 03.01.01 (#51) - As an admin, I want to remove registered campsites.
//   US 03.02.01 (#52) - As an admin, I want to remove profiles.
// Removing a campsite or an owner's profile marks their lotteries as removed. These tests check
// that the scheduled draw never draws a removed lottery. The removal Cloud Functions themselves
// (functions/adminRemoval.js) connect to Firestore when loaded, so they are not unit tested here.
// Run with: node --test removedLotteryDraw.test.js
const test = require("node:test");
const assert = require("node:assert/strict");

const { drawClosedLottery } = require("./lotteryDraw");

function fakeDb(lotteryData) {
    const writes = [];
    const reads = [];

    const db = {
        collection(name) {
            return {
                doc(id) {
                    return { collection: name, id };
                },
                where() {
                    throw new Error("A removed lottery should not query its entrants.");
                }
            };
        },
        async runTransaction(callback) {
            return callback({
                async get(reference) {
                    reads.push(reference);
                    return { exists: true, data: () => ({ ...lotteryData }) };
                },
                async getAll() {
                    throw new Error("A removed lottery should not read profiles.");
                },
                update(reference, data) {
                    writes.push({ reference, data });
                },
                set(reference, data) {
                    writes.push({ reference, data });
                }
            });
        }
    };

    return { db, writes, reads };
}

const closedLottery = {
    registrationEndAt: { toDate: () => new Date("2020-01-01T00:00:00Z") },
    winnerCount: 1,
    drawCompletedAt: null
};

test("a removed lottery is not drawn", async () => {
    const fake = fakeDb({ ...closedLottery, removed: true });

    const result = await drawClosedLottery(fake.db, "lottery-1");

    assert.deepEqual(result, { status: "removed", lotteryId: "lottery-1" });
});

test("drawing a removed lottery writes nothing", async () => {
    const fake = fakeDb({ ...closedLottery, removed: true });

    await drawClosedLottery(fake.db, "lottery-1");

    assert.equal(fake.writes.length, 0);
    assert.equal(fake.reads.length, 1);
});

test("a removed lottery is skipped even if it was already drawn", async () => {
    const fake = fakeDb({ ...closedLottery, removed: true, drawCompletedAt: new Date() });

    const result = await drawClosedLottery(fake.db, "lottery-1");

    assert.equal(result.status, "removed");
    assert.equal(fake.writes.length, 0);
});

test("a lottery that is not removed still goes on to the draw", async () => {
    const fake = fakeDb({ ...closedLottery, removed: false });

    // The fake refuses entrant queries, so reaching them proves the removed check let it through.
    await assert.rejects(
        () => drawClosedLottery(fake.db, "lottery-1"),
        /should not query its entrants/
    );
});
