// User story: US 02.12.01 (#50) - As a campsite owner, I want to message a user who is reserving
// my campsite.
// Tests the reservation-local date the message function uses to decide whether a stay is still
// active. The app side is covered by MessageReservationHolderTest.kt.
// Run with: node --test reservationMessages.test.js
const test = require("node:test");
const assert = require("node:assert/strict");
const { reservationLocalDate } = require("./reservationMessages");

test("Edmonton remains on the previous day after UTC midnight", () => {
    const now = new Date("2026-12-10T02:00:00Z");

    assert.equal(
        reservationLocalDate(now, "America/Edmonton"),
        "2026-12-09"
    );
});

test("Tokyo reaches the next day before UTC midnight", () => {
    const now = new Date("2026-12-10T18:00:00Z");

    assert.equal(
        reservationLocalDate(now, "Asia/Tokyo"),
        "2026-12-11"
    );
});

test("Edmonton daylight saving time is respected", () => {
    const now = new Date("2026-07-10T06:30:00Z");

    assert.equal(
        reservationLocalDate(now, "America/Edmonton"),
        "2026-07-10"
    );
});

test("Edmonton winter time is respected", () => {
    const now = new Date("2026-12-10T06:30:00Z");

    assert.equal(
        reservationLocalDate(now, "America/Edmonton"),
        "2026-12-09"
    );
});

test("missing timezone falls back to UTC", () => {
    const now = new Date("2026-12-10T02:00:00Z");

    assert.equal(
        reservationLocalDate(now),
        "2026-12-10"
    );
});

test("invalid timezone falls back to UTC", () => {
    const now = new Date("2026-12-10T02:00:00Z");

    assert.equal(
        reservationLocalDate(now, "Invalid/Zone"),
        "2026-12-10"
    );
});