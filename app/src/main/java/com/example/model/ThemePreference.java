package com.example.model;

public enum ThemePreference {
    LIGHT("Dia", "light"),
    DARK("Madrugada", "dark"),
    AUTO("Automático", "auto");

    private final String label;
    private final String wire;

    ThemePreference(String label, String wire) {
        this.label = label;
        this.wire = wire;
    }

    public String getLabel() {
        return label;
    }

    public String getWire() {
        return wire;
    }

    public static ThemePreference fromWire(String wire) {
        if ("dark".equals(wire)) return DARK;
        if ("auto".equals(wire)) return AUTO;
        return LIGHT;
    }
}
