package com.example.model;

public enum PumpSide {
    ESQUERDO("Esquerdo", "Esq"),
    DIREITO("Direito", "Dir"),
    AMBOS("Ambos", "Ambos");

    private final String wireName;
    private final String shortLabel;

    PumpSide(String wireName, String shortLabel) {
        this.wireName = wireName;
        this.shortLabel = shortLabel;
    }

    public String getWireName() {
        return wireName;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public static PumpSide fromWire(String value) {
        if (value == null) return null;
        for (PumpSide side : values()) {
            if (side.wireName.equals(value)) return side;
        }
        return null;
    }
}
