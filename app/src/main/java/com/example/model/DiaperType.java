package com.example.model;

public enum DiaperType {
    XIXI("Xixi"),
    COCO("Cocô"),
    AMBOS("Ambos");

    private final String wireName;

    DiaperType(String wireName) {
        this.wireName = wireName;
    }

    public String getWireName() {
        return wireName;
    }

    public static DiaperType fromWire(String value) {
        if (value == null) return null;
        for (DiaperType type : values()) {
            if (type.wireName.equals(value)) return type;
        }
        return null;
    }
}
