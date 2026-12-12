package com.example.medclock.diagnostics;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

public final class AppointmentScheduleUpdate {
    private AppointmentScheduleUpdate() {}

    public static String updatedJson(String savedJson, String appointmentId, String date, String time) {
        if (savedJson == null || appointmentId == null || appointmentId.trim().isEmpty()
                || date == null || time == null) return null;
        String newDate = date.trim();
        String newTime = time.trim();
        if (!newDate.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")
                || !newTime.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) return null;
        try {
            LocalDate.parse(newDate);
            LocalTime.parse(newTime);
            JSONArray records = new JSONArray(savedJson);
            JSONObject selected = null;
            for (int index = 0; index < records.length(); index++) {
                JSONObject record = records.optJSONObject(index);
                if (record != null && appointmentId.equals(record.opt("id"))) {
                    if (selected != null) return null;
                    selected = record;
                }
            }
            if (selected == null) return null;
            selected.put("date", newDate);
            selected.put("time", newTime);
            return records.toString();
        } catch (JSONException | DateTimeParseException error) {
            return null;
        }
    }
}
