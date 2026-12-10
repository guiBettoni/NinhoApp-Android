package com.example.model;

public enum AppTab {
    HOJE("Hoje"),
    REMEDIOS("Remédios"),
    HISTORICO("Histórico"),
    PEDIATRA("Pediatra");

    private final String label;

    AppTab(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
