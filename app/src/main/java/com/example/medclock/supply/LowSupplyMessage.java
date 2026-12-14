package com.example.medclock.supply;

/**
 * Value object representing formatted low medication supply notification title and message text.
 */
public final class LowSupplyMessage {
    private final String title;
    private final String body;

    private LowSupplyMessage(String body) {
        this.title = "Low medication supply";
        this.body = body;
    }

    /**
     * Factory method creating a formatted {@link LowSupplyMessage} instance.
     *
     * @param medicationName Name of the low-supply medication.
     * @param estimatedDays Estimated remaining supply in days (0..7).
     * @return Formatted {@link LowSupplyMessage} instance, or {@code null} if inputs are invalid.
     */
    public static LowSupplyMessage create(String medicationName, Integer estimatedDays) {
        if (medicationName == null || medicationName.trim().isEmpty() || estimatedDays == null
                || estimatedDays < 0 || estimatedDays > 7) return null;
        String remaining = estimatedDays == 0 ? "less than 1 day"
                : estimatedDays + (estimatedDays == 1 ? " day" : " days");
        return new LowSupplyMessage(medicationName.trim() + ": about " + remaining
                + " of recorded supply remaining. Arrange a refill.");
    }

    /**
     * Returns notification title string.
     *
     * @return Title text.
     */
    public String getTitle() { return title; }

    /**
     * Returns notification body text.
     *
     * @return Body text.
     */
    public String getBody() { return body; }
}
