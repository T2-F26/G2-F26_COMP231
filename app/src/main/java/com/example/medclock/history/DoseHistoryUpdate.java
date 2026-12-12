package com.example.medclock.history;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Validates and records dose responses in the shared history format.
public final class DoseHistoryUpdate {
    public static final String TAKEN = "Taken";
    public static final String NOT_TAKEN = "Not Taken";
    public static final String MISSED = "Missed";
    public static final long MISSED_DELAY_MILLIS = 300000L;

    private DoseHistoryUpdate() {}

    public static String recordTaken(String savedJson, String doseId, String medicationId,
            String medicationName, long scheduledTime, long responseTime) {
        if (responseTime < 0) return null;
        return update(savedJson, doseId, medicationId, medicationName, scheduledTime, TAKEN, responseTime);
    }

    public static String recordNotTaken(String savedJson, String doseId, String medicationId,
            String medicationName, long scheduledTime, long responseTime) {
        if (responseTime < 0) return null;
        return update(savedJson, doseId, medicationId, medicationName, scheduledTime, NOT_TAKEN, responseTime);
    }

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
