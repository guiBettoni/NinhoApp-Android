package com.example.model;

public enum MedicationFrequency {
    ONCE("1x", "1x ao dia", 24),
    TWICE("2x", "2x ao dia", 12),
    THREE_TIMES("3x", "3x ao dia", 8),
    FOUR_TIMES("4x", "4x ao dia", 6),
    SOS("sos", "Se necessário", 6);

    private final String wireName;
    private final String label;
    private final int defaultIntervalHours;

    MedicationFrequency(String wireName, String label, int defaultIntervalHours) {
        this.wireName = wireName;
        this.label = label;
        this.defaultIntervalHours = defaultIntervalHours;
    }

    public String getWireName() {
        return wireName;
    }

    public String getLabel() {
        return label;
    }

    public int getDefaultIntervalHours() {
        return defaultIntervalHours;
    }

    public static MedicationFrequency fromWire(String value) {
        if (value == null) return ONCE;
        for (MedicationFrequency f : values()) {
            if (f.wireName.equals(value)) return f;
        }
        return ONCE;
    }
}
