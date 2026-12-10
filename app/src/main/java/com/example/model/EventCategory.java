package com.example.model;

public enum EventCategory {
    FEEDING("feeding", "Mamada"),
    SLEEP("sleep", "Soninho"),
    PUMPING("pumping", "Extração"),
    MEDICATION("medication", "Remédio"),
    DIAPER("diaper", "Fralda"),
    OCCURRENCE("occurrence", "Ocorrência");

    private final String wireName;
    private final String label;

    EventCategory(String wireName, String label) {
        this.wireName = wireName;
        this.label = label;
    }

    public String getWireName() {
        return wireName;
    }

    public String getLabel() {
        return label;
    }

    public static EventCategory fromWire(String value) {
        if (value == null) return null;
        for (EventCategory c : values()) {
            if (c.wireName.equals(value)) return c;
        }
        return null;
    }
}
