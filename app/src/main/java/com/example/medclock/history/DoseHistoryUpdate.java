package com.example.medclock.history;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Validates and records dose responses in the shared JSON dose history format.
 */
public final class DoseHistoryUpdate {
    /** Status string representing a dose taken by the user. */
    public static final String TAKEN = "Taken";

    /** Status string representing a dose not taken by the user. */
    public static final String NOT_TAKEN = "Not Taken";

    /** Status string representing an unanswered missed dose. */
    public static final String MISSED = "Missed";

    /** Unanswered dose deadline threshold in milliseconds (5 minutes = 300,000 ms). */
    public static final long MISSED_DELAY_MILLIS = 300000L;

    private DoseHistoryUpdate() {}

    /**
     * Records a dose as Taken in the saved JSON history array.
     *
     * @param savedJson Currently saved JSON array string.
     * @param doseId Unique dose occurrence identifier.
     * @param medicationId Target medication identifier.
     * @param medicationName Display name of the medication.
     * @param scheduledTime Epoch millisecond scheduled dose time.
     * @param responseTime Epoch millisecond response timestamp.
     * @return Updated JSON string if successful; {@code null} if inputs are invalid.
     */
    public static String recordTaken(String savedJson, String doseId, String medicationId,
            String medicationName, long scheduledTime, long responseTime) {
        if (responseTime < 0) return null;
        return update(savedJson, doseId, medicationId, medicationName, scheduledTime, TAKEN, responseTime);
    }

    /**
     * Records a dose as Not Taken in the saved JSON history array.
     *
     * @param savedJson Currently saved JSON array string.
     * @param doseId Unique dose occurrence identifier.
     * @param medicationId Target medication identifier.
     * @param medicationName Display name of the medication.
     * @param scheduledTime Epoch millisecond scheduled dose time.
     * @param responseTime Epoch millisecond response timestamp.
     * @return Updated JSON string if successful; {@code null} if inputs are invalid.
     */
    public static String recordNotTaken(String savedJson, String doseId, String medicationId,
            String medicationName, long scheduledTime, long responseTime) {
        if (responseTime < 0) return null;
        return update(savedJson, doseId, medicationId, medicationName, scheduledTime, NOT_TAKEN, responseTime);
    }

    /**
     * Records a dose as Missed after notification deadline expiration.
     *
     * @param savedJson Currently saved JSON array string.
     * @param doseId Unique dose occurrence identifier.
     * @param medicationId Target medication identifier.
     * @param medicationName Display name of the medication.
     * @param scheduledTime Epoch millisecond scheduled dose time.
     * @param deliveredAt Epoch millisecond notification delivery timestamp.
     * @param checkedAt Epoch millisecond evaluation timestamp.
     * @param trackingEnabled Whether missed dose tracking is active.
     * @return Updated JSON string if successful; {@code null} if inputs are invalid or not due.
     */
    public static String recordMissed(String savedJson, String doseId, String medicationId,
            String medicationName, long scheduledTime, long deliveredAt, long checkedAt, boolean trackingEnabled) {
        if (!trackingEnabled || deliveredAt < 0 || checkedAt < deliveredAt
                || checkedAt - deliveredAt < MISSED_DELAY_MILLIS) return null;
        return update(savedJson, doseId, medicationId, medicationName, scheduledTime, MISSED, null);
    }

    private static String update(String savedJson, String doseId, String medicationId,
            String medicationName, long scheduledTime, String status, Long responseTime) {
        if (savedJson == null || blank(doseId) || blank(medicationId)
                || blank(medicationName) || scheduledTime < 0) return null;
        doseId = doseId.trim();
        medicationId = medicationId.trim();
        try {
            JSONArray records = new JSONArray(savedJson);
            JSONObject selected = null;
            for (int index = 0; index < records.length(); index++) {
                JSONObject record = records.optJSONObject(index);
                if (record == null) continue;
                boolean sameId = doseId.equals(record.opt("doseId"));
                Object existingTime = record.opt("scheduledTime");
                boolean sameOccurrence = medicationId.equals(record.opt("medicationId"))
                        && (existingTime instanceof Long || existingTime instanceof Integer)
                        && ((Number) existingTime).longValue() == scheduledTime;
                if (sameId && !sameOccurrence) return null;
                if (sameId || sameOccurrence) {
                    if (selected != null || blank(record.optString("doseId", ""))) return null;
                    selected = record;
                }
            }
            if (selected != null) {
                String previous = selected.optString("status", "");
                if (!TAKEN.equals(previous) && !NOT_TAKEN.equals(previous) && !MISSED.equals(previous)) return null;
                if (MISSED.equals(previous) && !MISSED.equals(status)) {
                    selected.put("wasMissed", true);
                    selected.put("status", status);
                    selected.put("responseTime", responseTime);
                    return records.toString();
                }
                return savedJson;
            }
            records.put(new JSONObject()
                    .put("doseId", doseId)
                    .put("medicationId", medicationId)
                    .put("medicationName", medicationName.trim())
                    .put("scheduledTime", scheduledTime)
                    .put("status", status)
                    .put("responseTime", responseTime == null ? JSONObject.NULL : responseTime));
            return records.toString();
        } catch (JSONException error) {
            return null;
        }
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
