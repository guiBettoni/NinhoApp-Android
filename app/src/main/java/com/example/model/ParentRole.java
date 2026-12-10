package com.example.model;

public enum ParentRole {
    MAE("Mãe"),
    PAI("Pai");

    private final String label;

    ParentRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ParentRole fromWire(String value) {
        if ("Mãe".equals(value)) return MAE;
        if ("Pai".equals(value)) return PAI;
        return null;
    }
}
