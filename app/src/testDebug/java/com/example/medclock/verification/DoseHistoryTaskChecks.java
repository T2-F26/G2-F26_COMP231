package com.example.medclock.verification;

import com.example.medclock.history.DoseHistoryUpdate;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Objects;

public final class DoseHistoryTaskChecks {
    private static int checks;
    private static final long SCHEDULED = 1796544000000L;

    public static void main(String[] args) throws Exception {
        System.out.println("Passed " + runAll() + " dose-history logic checks for US-26, US-27 and US-28.");
    }

    public static int runAll() throws Exception {
        checks = 0;
        String taken = taken("[]", "dose-1", "m1", SCHEDULED, SCHEDULED + 1000);
        JSONObject record = first(taken);
        equal(1, new JSONArray(taken).length(), "One Taken record is created");
        equal("Taken", record.getString("status"), "Taken status");
        equal("m1", record.getString("medicationId"), "Medication identity");
        equal(SCHEDULED, record.getLong("scheduledTime"), "Scheduled time preserved");
        equal(SCHEDULED + 1000, record.getLong("responseTime"), "Actual response time preserved");
        String repeated = taken;
        for (int index = 0; index < 20; index++) {
            repeated = taken(repeated, "dose-1", "m1", SCHEDULED, SCHEDULED + 2000 + index);
        }
        equal(taken, repeated, "Repeated Taken actions do not rewrite the record");
        equal(1, new JSONArray(repeated).length(), "Repeated Taken actions do not append duplicates");
        equal(taken, taken(taken, "different-id", "m1", SCHEDULED, SCHEDULED + 3000),
                "A changed action identifier cannot duplicate the same dose occurrence");
        check(taken(taken, "dose-1", "m2", SCHEDULED, SCHEDULED + 3000) == null,
                "Conflicting dose identity is rejected");
        equal(2, new JSONArray(taken(taken, "dose-2", "m1", SCHEDULED + 86400000, SCHEDULED + 86401000)).length(),
                "The next scheduled occurrence is a distinct record");
        equal(2, new JSONArray(taken(taken, "dose-other", "m2", SCHEDULED, SCHEDULED + 1000)).length(),
                "Different medications at the same time are distinct");

        String notTaken = notTaken("[]", SCHEDULED + 2000);
        equal("Not Taken", first(notTaken).getString("status"), "Not Taken status");
        equal("Sample medication", first(notTaken).getString("medicationName"), "Medication name saved");
        equal(SCHEDULED + 2000, first(notTaken).getLong("responseTime"), "Not Taken response time saved");
        equal(notTaken, notTaken(notTaken, SCHEDULED + 3000), "Repeated Not Taken is idempotent");
        equal(notTaken, taken(notTaken, "dose-1", "m1", SCHEDULED, SCHEDULED + 4000),
                "An existing explicit Not Taken response is preserved");
        equal(taken, notTaken(taken, SCHEDULED + 5000), "An existing explicit Taken response is preserved");

        long deadline = SCHEDULED + DoseHistoryUpdate.MISSED_DELAY_MILLIS;
        check(missed("[]", deadline - 1, true) == null, "Missed is not saved before five minutes");
        String missed = missed("[]", deadline, true);
        equal(1, new JSONArray(missed).length(), "One Missed record is created at the deadline");
        equal("Missed", first(missed).getString("status"), "Missed status");
        equal(SCHEDULED, first(missed).getLong("scheduledTime"), "Missed scheduled time preserved");
        check(first(missed).isNull("responseTime"), "No response time is invented for Missed");
        equal(missed, missed(missed, deadline + 1000, true), "Repeated timeout does not duplicate Missed");
        check(missed("[]", deadline, false) == null, "Disabled tracking creates no Missed record");
        check(missed(missed, deadline + 1000, false) == null, "Disabled tracking rejects a new timeout action");
        equal("Missed", first(missed).getString("status"), "Existing history remains available with tracking disabled");
        equal(taken, missed(taken, deadline, true), "Timeout preserves Taken");
        equal(notTaken, missed(notTaken, deadline, true), "Timeout preserves Not Taken");
        check(missed("[]", SCHEDULED - 1, true) == null, "A clock before delivery is rejected");

        String corrected = notTaken(missed, deadline - 1);
        equal(1, new JSONArray(corrected).length(), "A response racing the timeout updates one record");
        equal("Not Taken", first(corrected).getString("status"), "Explicit response takes precedence over automatic Missed");
        equal(deadline - 1, first(corrected).getLong("responseTime"), "Racing response keeps its actual timestamp");
        equal(corrected, missed(corrected, deadline + 1000, true), "A later timeout cannot undo the explicit response");
        String late = taken(missed, "dose-1", "m1", SCHEDULED, deadline + 1000);
        equal("Taken", first(late).getString("status"), "An explicit late response corrects automatic Missed");
        equal(deadline + 1000, first(late).getLong("responseTime"), "A late response is not backdated");
        equal(1, new JSONArray(late).length(), "A late response creates no duplicate");

        JSONObject other = new JSONObject().put("doseId", "other").put("medicationId", "m2")
                .put("medicationName", "Other sample").put("scheduledTime", SCHEDULED)
                .put("status", "Taken").put("responseTime", SCHEDULED + 10).put("notes", "Keep");
        String withOther = taken(new JSONArray().put(other).toString(), "dose-1", "m1", SCHEDULED, SCHEDULED + 1000);
        equal(2, new JSONArray(withOther).length(), "An unrelated history record is preserved");
        equal("Keep", new JSONArray(withOther).getJSONObject(0).getString("notes"), "Unknown record fields are preserved");
        check(taken("broken", "dose-1", "m1", SCHEDULED, SCHEDULED + 1000) == null, "Corrupt history is not replaced");
        check(taken("{}", "dose-1", "m1", SCHEDULED, SCHEDULED + 1000) == null, "Wrong history shape is rejected");
        check(taken(null, "dose-1", "m1", SCHEDULED, SCHEDULED + 1000) == null, "Null storage input is rejected");
        check(taken("[]", " ", "m1", SCHEDULED, SCHEDULED + 1000) == null, "Blank dose identity is rejected");
        check(taken("[]", "dose-1", " ", SCHEDULED, SCHEDULED + 1000) == null, "Blank medication identity is rejected");
        check(taken("[]", "dose-1", "m1", -1, SCHEDULED + 1000) == null, "Invalid scheduled timestamp is rejected");
        check(taken("[]", "dose-1", "m1", SCHEDULED, -1) == null, "Invalid response timestamp is rejected");
        String duplicates = new JSONArray().put(first(taken)).put(first(taken)).toString();
        check(taken(duplicates, "dose-1", "m1", SCHEDULED, SCHEDULED + 1000) == null,
                "Ambiguous existing duplicates are not silently rewritten");
        return checks;
    }

    private static String taken(String saved, String doseId, String medicationId, long scheduled, long response) {
        return DoseHistoryUpdate.recordTaken(saved, doseId, medicationId, "Sample medication", scheduled, response);
    }

    private static String notTaken(String saved, long response) {
        return DoseHistoryUpdate.recordNotTaken(saved, "dose-1", "m1", "Sample medication", SCHEDULED, response);
    }

    private static String missed(String saved, long now, boolean enabled) {
        return DoseHistoryUpdate.recordMissed(saved, "dose-1", "m1", "Sample medication", SCHEDULED, SCHEDULED, now, enabled);
    }

    private static JSONObject first(String saved) throws Exception { return new JSONArray(saved).getJSONObject(0); }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        checks++;
    }

    private static void equal(Object expected, Object actual, String name) {
        check(Objects.equals(expected, actual), name);
    }
}
