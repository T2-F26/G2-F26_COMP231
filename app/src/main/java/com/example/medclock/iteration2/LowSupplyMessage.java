package com.example.medclock.iteration2;

public final class LowSupplyMessage {
    private final String title;
    private final String body;

    private LowSupplyMessage(String body) {
        this.title = "Low medication supply";
        this.body = body;
    }

    public static LowSupplyMessage create(String medicationName, Integer estimatedDays) {
        if (medicationName == null || medicationName.trim().isEmpty() || estimatedDays == null
                || estimatedDays < 0 || estimatedDays > 7) return null;
        String remaining = estimatedDays == 0 ? "less than 1 day"
                : estimatedDays + (estimatedDays == 1 ? " day" : " days");
        return new LowSupplyMessage(medicationName.trim() + ": about " + remaining
                + " of recorded supply remaining. Arrange a refill.");
    }

    public String getTitle() { return title; }
    public String getBody() { return body; }
}
