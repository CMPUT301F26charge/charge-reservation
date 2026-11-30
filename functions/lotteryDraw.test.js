// User story: US 02.05.01 (#40) - As a campsite owner, I want the system to automatically draw
// winners after the registration period ends.
// This file also checks the server side of:
//   US 01.03.01 (#9) / US 01.03.02 (#10) - winners and non-selected entrants get result alerts.
//   US 01.10.01 (#23) - entrants who opted out get no alert, but their result is still saved.
//   US 02.04.05 (#37) - the draw selects the configured number of winners, or everyone if fewer.
// Run with: node --test lotteryDraw.test.js
const test = require("node:test");
const assert = require("node:assert/strict");

const { selectWinners, drawClosedLottery } = require("./lotteryDraw");

test("selects the requested number of winners", () => {
    const entrants = ["A", "B", "C", "D", "E"];

    const winners = selectWinners(entrants, 3);

    assert.equal(winners.length, 3);
    assert.equal(new Set(winners).size, 3);

    for (const winner of winners) {
        assert.ok(entrants.includes(winner));
    }
});

test("selects everyone when entrants are fewer than spots", () => {
    const winners = selectWinners(["A", "B"], 5);

    assert.equal(winners.length, 2);
    assert.deepEqual(new Set(winners), new Set(["A", "B"]));
});

test("handles an empty waitlist", () => {
    assert.deepEqual(selectWinners([], 5), []);
});

test("does not modify the original entrants array", () => {
    const entrants = ["A", "B", "C"];
    const original = [...entrants];

    selectWinners(entrants, 2);

    assert.deepEqual(entrants, original);
});

test("rejects invalid winner counts", () => {
    assert.throws(() => selectWinners(["A"], -1));
    assert.throws(() => selectWinners(["A"], 1.5));
});

test("winners are not always selected in input order", () => {
    const entrants = ["A", "B", "C", "D", "E"];

    const results = new Set();

    for (let i = 0; i < 100; i++) {
        results.add(selectWinners(entrants, 1)[0]);
    }

    assert.ok(results.size > 1);
});


function createFakeFirestore(entrantIds = ["A", "B"]) {
    const lotteryId = "test-lottery";
    const lotteryData = {
        registrationEndAt: {
            toDate: () => new Date("2020-01-01T00:00:00Z")
        },
        winnerCount: 1,
        drawCompletedAt: null,
        waitlistCount: entrantIds.length
    };

    const participants = entrantIds.map((entrantId) => ({
        id: `participant-${entrantId}`,
        entrantId,
        status: "WAITING"
    }));
    const profiles = new Map(entrantIds.map((id) => [id, {}]));
    const notifications = new Map();

    const lotteryRef = {
        id: lotteryId,
        kind: "lottery"
    };

    const db = {
        collection(name) {
            return {
                doc(id) {
                    return { id, collection: name, kind: name };
                },
                where(field, operator, value) {
                    const filters = [[field, value]];

                    const query = {
                        where(nextField, nextOperator, nextValue) {
                            filters.push([nextField, nextValue]);
                            return query;
                        },
                        limit() {
                            return query;
                        },
                        collectionName: name,
                        filters
                    };

                    return query;
                }
            };
        },

        async runTransaction(callback) {
            const writes = [];

            const transaction = {
                async get(reference) {
                    if (reference.collection === "lotteries") {
                        return {
                            exists: true,
                            data: () => ({ ...lotteryData })
                        };
                    }

                    const matching = participants.filter(participant =>
                        reference.filters.every(([field, value]) =>
                            (field === "lotteryId"
                                ? lotteryId
                                : participant[field]) === value
                        )
                    );

                    return {
                        size: matching.length,
                        docs: matching.map(participant => ({
                            id: participant.id,
                            ref: {
                                kind: "participant",
                                participant
                            },
                            get(field) {
                                return participant[field];
                            }
                        }))
                    };
                },

                async getAll(...referencesAndOptions) {
                    assert.equal(writes.length, 0);
                    return referencesAndOptions.slice(0, -1).map(({ id }) => ({
                        id,
                        exists: profiles.has(id),
                        get: (field) => profiles.get(id)?.[field]
                    }));
                },
                
                update(reference, data) {
                    writes.push({ type: "update", reference, data });
                },

                set(reference, data) {
                    writes.push({ type: "set", reference, data });
                }
            };

            const result = await callback(transaction);

            // Apply changes only after the transaction completes.
            for (const write of writes) {
                if (write.type === "set") {
                    notifications.set(write.reference.id, write.data);
                } else if (write.reference.kind === "participant") {
                    Object.assign(write.reference.participant, write.data);
                } else {
                    Object.assign(lotteryData, write.data);
                }
            }

            return result;
        }
    };

    return { db, lotteryId, lotteryData, participants, profiles, notifications };
}

test("creates one notification for each lottery result", async () => {
    const fake = createFakeFirestore();

    const result = await drawClosedLottery(fake.db, fake.lotteryId);

    assert.equal(result.status, "completed");
    assert.equal(result.winnersSelected, 1);
    assert.equal(fake.notifications.size, 2);

    const invited = fake.participants.filter(p => p.status === "INVITED");
    const rejected = fake.participants.filter(p => p.status === "NOT_SELECTED");

    assert.equal(invited.length, 1);
    assert.equal(rejected.length, 1);

    for (const participant of fake.participants) {
        const notification = fake.notifications.get(
            `lottery-result-${participant.id}`
        );

        assert.ok(notification);
        assert.equal(notification.recipientId, participant.entrantId);
        assert.equal(notification.lotteryId, fake.lotteryId);
        assert.equal(notification.type, "SYSTEM");
        assert.equal(notification.sendStatus, "SENT");
    }
});

test("winner and loser receive the correct messages", async () => {
    const fake = createFakeFirestore();

    await drawClosedLottery(fake.db, fake.lotteryId);

    for (const participant of fake.participants) {
        const notification = fake.notifications.get(
            `lottery-result-${participant.id}`
        );

        if (participant.status === "INVITED") {
            assert.match(notification.content, /Congratulations/);
        } else {
            assert.match(notification.content, /not selected/);
        }
    }
});

test("drawing an already completed lottery creates no duplicates", async () => {
    const fake = createFakeFirestore();

    await drawClosedLottery(fake.db, fake.lotteryId);
    const firstNotifications = new Map(fake.notifications);

    const secondResult = await drawClosedLottery(fake.db, fake.lotteryId);

    assert.equal(secondResult.status, "already_completed");
    assert.equal(fake.notifications.size, 2);
    assert.deepEqual(fake.notifications, firstNotifications);
});

test("saves results for opted-out entrants without sending them alerts", async () => {
    const fake = createFakeFirestore();
    fake.profiles.set("A", { notificationEnabled: false });

    await drawClosedLottery(fake.db, fake.lotteryId);

    assert.ok(fake.participants.every(({ status }) =>
        status === "INVITED" || status === "NOT_SELECTED"
    ));
    assert.equal(fake.notifications.has("lottery-result-participant-A"), false);
    assert.equal(fake.notifications.has("lottery-result-participant-B"), true);
});

test("completes a draw with 251 waiting entrants", async () => {
    const entrantIds = Array.from({ length: 251 }, (_, index) => `entrant-${index}`);
    const fake = createFakeFirestore(entrantIds);

    const result = await drawClosedLottery(fake.db, fake.lotteryId);

    assert.equal(result.status, "completed");
    assert.equal(result.totalEntrants, 251);
    assert.equal(fake.participants.filter(({ status }) => status === "INVITED").length, 1);
    assert.equal(fake.participants.filter(({ status }) => status === "NOT_SELECTED").length, 250);
    assert.equal(fake.notifications.size, 251);
    assert.equal(fake.lotteryData.waitlistCount, 0);
    assert.ok(fake.lotteryData.drawCompletedAt instanceof Date);
});

test("only active entrants can win, including entrants who opted out", async () => {
    const fake = createFakeFirestore(["deleted", "removed", "non-entrant", "opted-out"]);
    fake.profiles.delete("deleted");
    fake.profiles.set("removed", { removed: true });
    fake.profiles.set("non-entrant", { isEntrant: false });
    fake.profiles.set("opted-out", { isEntrant: true, notificationEnabled: false });

    const result = await drawClosedLottery(fake.db, fake.lotteryId);

    assert.deepEqual(result.winnerIds, ["opted-out"]);
    assert.deepEqual(
        fake.participants.map(({ status }) => status),
        ["CANCELLED", "CANCELLED", "CANCELLED", "INVITED"]
    );
    assert.equal(fake.notifications.size, 0);
});

test("US 02.05.01: does not draw before registration closes", async () => {
    const fake = createFakeFirestore();

    fake.lotteryData.registrationEndAt = {
        toDate: () => new Date("2099-01-01T00:00:00Z")
    };

    const result = await drawClosedLottery(fake.db, fake.lotteryId);

    assert.equal(result.status, "not_closed");
    assert.equal(fake.lotteryData.drawCompletedAt, null);
    assert.equal(fake.notifications.size, 0);
    assert.ok(fake.participants.every(p => p.status === "WAITING"));
});

test("US 02.05.01: rejects a lottery without a valid winner count", async () => {
    const fake = createFakeFirestore();
    fake.lotteryData.winnerCount = 0;

    await assert.rejects(
        drawClosedLottery(fake.db, fake.lotteryId),
        /Invalid configured winner count/
    );

    assert.equal(fake.lotteryData.drawCompletedAt, null);
    assert.equal(fake.notifications.size, 0);
});

test("US 02.05.01: handles a lottery with no entrants", async () => {
    const fake = createFakeFirestore([]);

    const result = await drawClosedLottery(fake.db, fake.lotteryId);

    assert.equal(result.status, "completed");
    assert.equal(result.totalEntrants, 0);
    assert.equal(result.winnersSelected, 0);
    assert.equal(fake.notifications.size, 0);
    assert.equal(fake.lotteryData.waitlistCount, 0);
    assert.ok(fake.lotteryData.drawCompletedAt instanceof Date);
});

test("US 02.05.01: rejects a missing lottery ID", async () => {
    const fake = createFakeFirestore();

    await assert.rejects(
        drawClosedLottery(fake.db, ""),
        /Lottery ID is required/
    );

    assert.equal(fake.notifications.size, 0);
});
