package com.example.model;

public enum FeedingType {
    PEITO_ESQUERDO("Peito Esquerdo", "Peito Esq"),
    PEITO_DIREITO("Peito Direito", "Peito Dir"),
    AMBOS_OS_PEITOS("Ambos os Peitos", "Ambos"),
    FORMULA("Fórmula", "Fórmula"),
    LEITE_MATERNO_MAMADEIRA("Leite Materno (Mamadeira)", "Mamadeira");

    private final String wireName;
    private final String shortLabel;

    FeedingType(String wireName, String shortLabel) {
        this.wireName = wireName;
        this.shortLabel = shortLabel;
    }

    public String getWireName() {
        return wireName;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public boolean isBottle() {
        return this == FORMULA || this == LEITE_MATERNO_MAMADEIRA;
    }

    public static FeedingType fromWire(String value) {
        if (value == null) return null;
        for (FeedingType t : values()) {
            if (t.wireName.equals(value)) return t;
        }
        return null;
    }
}
