import { test } from "node:test";
import assert from "node:assert/strict";
import {
    isUnregistered,
    parseEvent,
    requestBody,
    safeEqual,
    shouldDeliverPush,
} from "./notification_logic.ts";
const id = "00000000-0000-4000-8000-000000000001";
test("webhooks accept only supported source IDs, ignoring forged recipients", () => {
    assert.deepEqual(
        parseEvent({
            table: "ride_requests",
            record: { request_id: id, user_id: "forged" },
        }),
        { table: "ride_requests", id },
    );
    for (
        const value of [null, {}, { table: "users", record: { usersId: id } }, {
            table: "bookings",
            record: { booking_id: "bad" },
        }]
    ) assert.throws(() => parseEvent(value));
});
test("secret equality requires full matching input", () => {
    assert.equal(safeEqual("secret", "secret"), true);
    assert.equal(safeEqual("secret", "secreT"), false);
    assert.equal(safeEqual("secret", "secretx"), false);
});
test("only explicit FCM UNREGISTERED errors invalidate tokens", () => {
    assert.equal(
        isUnregistered({ error: { code: 404, status: "NOT_FOUND" } }),
        false,
    );
    assert.equal(
        isUnregistered({
            error: { details: [{ errorCode: "SENDER_ID_MISMATCH" }] },
        }),
        false,
    );
    assert.equal(
        isUnregistered({ error: { details: [{ errorCode: "UNREGISTERED" }] } }),
        true,
    );
    assert.equal(isUnregistered(null), false);
});
test("matching text shows requested seats, not fabricated vehicle availability", () => {
    assert.match(requestBody(2, 1.3333), /request for 2 seat/);
    assert.match(requestBody(2, 1.3333), /1.33 kg/);
});
test("FR2.2: the alert names the departure time (Malaysia) and destination when known", () => {
    assert.equal(
        requestBody(1, 0.2222, "2026-12-24T09:30:00Z", "Kolej Kediaman Keempat"),
        "Departs Thu 24 Dec, 17:30 to Kolej Kediaman Keempat. A request for 1 seat(s) matches your route. Estimated CO2 saved: 0.22 kg.",
    );
    assert.match(requestBody(1, 0.5, "2026-12-24T09:30:00Z", "  "), /^Departs Thu 24 Dec, 17:30\. A request/);
    assert.match(requestBody(1, 0.5, "not a date", "FSKTM"), /^To FSKTM\. A request/);
});

test("push delivery respects account settings, category and Malaysia quiet hours", () => {
    const settings = {
        push_enabled: true,
        ride_requests: false,
        booking_updates: true,
        chat_messages: false,
        quiet_hours: true,
    };
    assert.equal(shouldDeliverPush("messages", undefined, 23), true);
    assert.equal(shouldDeliverPush("ride_requests", settings, 12), false);
    assert.equal(shouldDeliverPush("messages", settings, 12), false);
    assert.equal(shouldDeliverPush("bookings", settings, 21), true);
    assert.equal(shouldDeliverPush("bookings", settings, 22), false);
    assert.equal(shouldDeliverPush("bookings", settings, 6), false);
    assert.equal(shouldDeliverPush("bookings", settings, 7), true);
    assert.equal(shouldDeliverPush("sos_alerts", settings, 23), true);
    assert.equal(shouldDeliverPush("sos_alerts", { ...settings, push_enabled: false }, 12), false);
});
