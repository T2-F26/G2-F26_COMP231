package com.example.medclock.diagnostics;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

public final class MedicationSupplySchedule {
    private final String medicationId;
    private final String medicationName;
    private final Double supplyQuantity;
    private final String supplyUnit;
    private final String dosage;
    private final List<String> doseTimes;
    private final Long stockUpdatedAtMillis;

    private MedicationSupplySchedule(JSONObject record) {
        medicationId = text(record, "id");
        medicationName = text(record, "name");
        supplyUnit = text(record, "supplyUnit");
        dosage = text(record, "dosage");
        Object quantity = record.opt("supplyQuantity");
        Double amount = quantity instanceof Number ? ((Number) quantity).doubleValue() : null;
        supplyQuantity = amount != null && Double.isFinite(amount) && amount >= 0 ? amount : null;
        Object timestamp = record.opt("stockUpdatedAtMillis");
        Long updated = timestamp instanceof Long || timestamp instanceof Integer
                ? ((Number) timestamp).longValue() : null;
        stockUpdatedAtMillis = updated != null && updated >= 0 ? updated : null;
        doseTimes = Collections.unmodifiableList(readTimes(record.optJSONArray("doseTimes")));
    }

    public static MedicationSupplySchedule read(String savedJson, String medicationId) {
        if (savedJson == null || medicationId == null || medicationId.trim().isEmpty()) return null;
        try {
            JSONArray records = new JSONArray(savedJson);
            JSONObject selected = null;
            for (int index = 0; index < records.length(); index++) {
                JSONObject record = records.optJSONObject(index);
                if (record != null && medicationId.equals(text(record, "id"))) {
                    if (selected != null) return null;
                    selected = record;
                }
            }
            return selected == null ? null : new MedicationSupplySchedule(selected);
        } catch (JSONException error) {
            return null;
        }
    }

    private static String text(JSONObject record, String key) {
        Object value = record.opt(key);
        return value instanceof String ? ((String) value).trim() : "";
    }

    private static List<String> readTimes(JSONArray savedTimes) {
        List<String> times = new ArrayList<>();
        if (savedTimes == null) return times;
        for (int index = 0; index < savedTimes.length(); index++) {
            Object value = savedTimes.opt(index);
            if (!(value instanceof String)) return new ArrayList<>();
            String time = ((String) value).trim();
            if (!time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) return new ArrayList<>();
            LocalTime.parse(time);
            times.add(time);
        }
        return new HashSet<>(times).size() == times.size() ? times : new ArrayList<>();
    }

    public String getMedicationId() { return medicationId; }
    public String getMedicationName() { return medicationName; }
    public Double getSupplyQuantity() { return supplyQuantity; }
    public String getSupplyUnit() { return supplyUnit; }
    public String getDosage() { return dosage; }
    public List<String> getDoseTimes() { return doseTimes; }
    public Long getStockUpdatedAtMillis() { return stockUpdatedAtMillis; }
}
