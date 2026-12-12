package com.example.medclock.verification;

import com.example.medclock.diagnostics.MedicationSupplySchedule;
import com.example.medclock.diagnostics.AppointmentScheduleUpdate;
import com.example.medclock.supply.LowSupplyMessage;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Objects;

public final class SupplyAppointmentChecks {
    private static int checks;
    private static final String MEDICATIONS = "[{\"id\":\"m1\",\"name\":\"Sample medication\","
            + "\"supplyQuantity\":30,\"supplyUnit\":\"tablets\",\"dosage\":\"1\","
            + "\"doseTimes\":[\"08:00\",\"20:00\"],\"stockUpdatedAtMillis\":1796338800000}]";
    private static final String APPOINTMENTS = "[{\"id\":\"a1\",\"doctorName\":\"Example doctor\","
            + "\"date\":\"2026-12-06\",\"time\":\"09:00\",\"notes\":\"Keep this note\","
            + "\"custom\":{\"keep\":true}},{\"id\":\"a2\",\"date\":\"2026-12-07\","
            + "\"time\":\"10:00\",\"extra\":7}]";

    public static void main(String[] args) throws Exception {
        System.out.println("Passed " + runAll() + " logic checks for US-13, US-14 and US-18.");
    }

    public static int runAll() throws Exception {
        checks = 0;
        checkSupplyRetrieval();
        checkLowSupplyMessage();
        checkAppointmentUpdate();
        return checks;
    }

    private static void checkSupplyRetrieval() {
        MedicationSupplySchedule record = MedicationSupplySchedule.read(MEDICATIONS, "m1");
        check(record != null, "Saved medication is retrieved");
        equal("m1", record.getMedicationId(), "Medication identity");
        equal("Sample medication", record.getMedicationName(), "Medication name");
        equal(30.0, record.getSupplyQuantity(), "Saved quantity");
        equal("tablets", record.getSupplyUnit(), "Saved supply unit");
        equal("1", record.getDosage(), "Saved dosage");
        equal(Arrays.asList("08:00", "20:00"), record.getDoseTimes(), "Saved daily times");
        equal(1796338800000L, record.getStockUpdatedAtMillis(), "Saved stock timestamp");
        check(MedicationSupplySchedule.read(MEDICATIONS, "missing") == null, "Unknown medication");
        check(MedicationSupplySchedule.read("broken", "m1") == null, "Corrupt storage");
        check(MedicationSupplySchedule.read("{}", "m1") == null, "Wrong storage shape");
        check(MedicationSupplySchedule.read(null, "m1") == null, "Absent storage");
        check(MedicationSupplySchedule.read(MEDICATIONS, " ") == null, "Blank identity");
        MedicationSupplySchedule missing = MedicationSupplySchedule.read("[{\"id\":\"m1\"}]", "m1");
        check(missing.getSupplyQuantity() == null, "Missing supply stays unavailable");
        check(missing.getDoseTimes().isEmpty(), "Missing schedule stays unavailable");
        equal(0.0, MedicationSupplySchedule.read(
                "[{\"id\":\"m1\",\"supplyQuantity\":0}]", "m1").getSupplyQuantity(), "Zero is preserved");
        check(MedicationSupplySchedule.read("[{\"id\":\"m1\",\"supplyQuantity\":-1}]", "m1")
                .getSupplyQuantity() == null, "Negative supply rejected");
        check(MedicationSupplySchedule.read("[{\"id\":\"m1\",\"doseTimes\":[\"25:00\"]}]", "m1")
                .getDoseTimes().isEmpty(), "Invalid saved schedule rejected");
        check(MedicationSupplySchedule.read("[{\"id\":\"m1\",\"doseTimes\":[\"08:00\",\"08:00\"]}]", "m1")
                .getDoseTimes().isEmpty(), "Duplicate saved dose times rejected");
        check(MedicationSupplySchedule.read("[{\"id\":\"m1\"},{\"id\":\"m1\"}]", "m1") == null,
                "Ambiguous medication identity rejected");
        boolean readOnly = false;
        try { record.getDoseTimes().add("12:00"); }
        catch (UnsupportedOperationException expected) { readOnly = true; }
        check(readOnly, "Retrieved schedule cannot be changed accidentally");
    }

    private static void checkLowSupplyMessage() {
        LowSupplyMessage message = LowSupplyMessage.create("Sample medication", 7);
        check(message != null, "Seven days is eligible");
        equal("Low medication supply", message.getTitle(), "Notification title");
        check(message.getBody().contains("Sample medication"), "Medication is identified");
        check(message.getBody().contains("7 days"), "Remaining days are shown");
        check(LowSupplyMessage.create("Sample", 8) == null, "Above threshold produces no message");
        check(LowSupplyMessage.create("Sample", -1) == null, "Invalid estimate rejected");
        check(LowSupplyMessage.create("Sample", null) == null, "Missing estimate rejected");
        check(LowSupplyMessage.create(" ", 2) == null, "Blank medication rejected");
        check(LowSupplyMessage.create(null, 2) == null, "Missing medication rejected");
        check(LowSupplyMessage.create("Sample", 1).getBody().contains("1 day of"), "Singular day wording");
        check(LowSupplyMessage.create("Sample", 0).getBody().contains("less than 1 day"), "Zero full days wording");
        check(LowSupplyMessage.create("  Sample  ", 2).getBody().startsWith("Sample:"), "Name is trimmed");
    }

    private static void checkAppointmentUpdate() throws Exception {
        String updated = AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", "2026-12-08", "11:30");
        check(updated != null, "Valid appointment change succeeds");
        JSONArray records = new JSONArray(updated);
        JSONObject selected = records.getJSONObject(0);
        equal("2026-12-08", selected.getString("date"), "New appointment date");
        equal("11:30", selected.getString("time"), "New appointment time");
        equal("Example doctor", selected.getString("doctorName"), "Doctor remains unchanged");
        equal("Keep this note", selected.getString("notes"), "Notes remain unchanged");
        check(selected.getJSONObject("custom").getBoolean("keep"), "Unknown fields remain unchanged");
        equal("2026-12-07", records.getJSONObject(1).getString("date"), "Other appointment date preserved");
        equal("10:00", records.getJSONObject(1).getString("time"), "Other appointment time preserved");
        equal(7, records.getJSONObject(1).getInt("extra"), "Other appointment metadata preserved");
        equal(2, records.length(), "No appointment is added or deleted");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", "2027-02-29", "11:30") == null,
                "Invalid leap date rejected");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", "2028-02-29", "11:30") != null,
                "Valid leap date accepted");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", "2026-12-08", "24:00") == null,
                "Invalid hour rejected");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", "2026-12-08", "11:60") == null,
                "Invalid minute rejected");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", "", "11:30") == null,
                "Missing date rejected");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "missing", "2026-12-08", "11:30") == null,
                "Unknown appointment rejected");
        check(AppointmentScheduleUpdate.updatedJson("broken", "a1", "2026-12-08", "11:30") == null,
                "Corrupt appointment storage rejected");
        check(AppointmentScheduleUpdate.updatedJson("[{\"id\":\"a1\"},{\"id\":\"a1\"}]", "a1", "2026-12-08", "11:30") == null,
                "Duplicate appointment identity rejected");
        String trimmed = AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", " 2026-12-08 ", " 11:30 ");
        equal("11:30", new JSONArray(trimmed).getJSONObject(0).getString("time"), "Input whitespace is trimmed");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", "2026-2-08", "11:30") == null,
                "Nonstandard date rejected");
        check(AppointmentScheduleUpdate.updatedJson(APPOINTMENTS, "a1", null, "11:30") == null,
                "Null date rejected");
        check(AppointmentScheduleUpdate.updatedJson("[]", "a1", "2026-12-08", "11:30") == null,
                "Empty storage does not create an appointment");
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        checks++;
    }

    private static void equal(Object expected, Object actual, String name) {
        check(Objects.equals(expected, actual), name);
    }
}
