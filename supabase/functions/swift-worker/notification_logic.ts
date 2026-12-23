/** Pure routing helpers: safe to test without Supabase/Firebase credentials. */
export const sourceKeys = {
    bookings: "booking_id",
    messages: "message_id",
    sos_alerts: "alert_id",
    ride_requests: "request_id",
    notifications: "notification_id",
} as const;
export type SourceTable = keyof typeof sourceKeys;
export function parseEvent(value: unknown): { table: SourceTable; id: string } {
    if (!value || typeof value !== "object") throw new Error("Invalid event");
    const event = value as Record<string, unknown>;
    if (
        typeof event.table !== "string" ||
        !Object.hasOwn(sourceKeys, event.table)
    ) throw new Error("Unsupported table");
    const table = event.table as SourceTable;
    const record = event.record as Record<string, unknown> | undefined;
    const id = record?.[sourceKeys[table]];
    if (
        typeof id !== "string" ||
        !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(
            id,
        )
    ) throw new Error("Invalid source ID");
    return { table, id };
}
export function safeEqual(a: string, b: string): boolean {
    if (a.length !== b.length) return false;
    let diff = 0;
    for (let i = 0; i < a.length; i++) {
        diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
    }
    return diff === 0;
}
export function isUnregistered(response: unknown): boolean {
    const value = response as
        | { error?: { details?: { errorCode?: string }[] } }
        | null;
    return value?.error?.details?.some((detail) =>
        detail.errorCode === "UNREGISTERED"
    ) === true;
}
export type PushPreferences = {
    push_enabled: boolean;
    ride_requests: boolean;
    booking_updates: boolean;
    chat_messages: boolean;
    quiet_hours: boolean;
};

export function shouldDeliverPush(
    table: SourceTable,
    preferences: PushPreferences | undefined,
    malaysiaHour: number,
): boolean {
    if (!preferences) return true;
    if (!preferences.push_enabled) return false;
    if (table === "sos_alerts") return true;
    if (preferences.quiet_hours && (malaysiaHour >= 22 || malaysiaHour < 7)) return false;
    return {
        bookings: preferences.booking_updates,
        messages: preferences.chat_messages,
        ride_requests: preferences.ride_requests,
        // Inbox rows are ride and booking updates (on the way, arrived, accepted, ...).
        notifications: preferences.booking_updates,
    }[table];
}

/** "Wed 24 Dec, 17:30" in Malaysia time, or null for a missing or invalid timestamp. */
export function malaysiaTime(iso: unknown): string | null {
    if (typeof iso !== "string") return null;
    const when = new Date(iso);
    if (Number.isNaN(when.getTime())) return null;
    const p = Object.fromEntries(
        new Intl.DateTimeFormat("en-GB", {
            timeZone: "Asia/Kuala_Lumpur", weekday: "short", day: "numeric", month: "short",
            hour: "2-digit", minute: "2-digit", hour12: false,
        }).formatToParts(when).map((part) => [part.type, part.value]),
    );
    return `${p.weekday} ${p.day} ${p.month}, ${p.hour}:${p.minute}`;
}

/** FR2.2: departure time, destination, requested seats and the estimated CO2 saved. */
export function requestBody(
    seats: number,
    estimatedCo2: number,
    departure?: unknown,
    destination?: unknown,
): string {
    const when = malaysiaTime(departure);
    const where = typeof destination === "string" && destination.trim() ? destination.trim() : null;
    const trip = when && where ? `Departs ${when} to ${where}. ` : when ? `Departs ${when}. ` : where ? `To ${where}. ` : "";
    return `${trip}A request for ${seats} seat(s) matches your route. Estimated CO2 saved: ${
        estimatedCo2.toFixed(2)
    } kg.`;
}
