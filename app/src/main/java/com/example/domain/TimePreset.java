package com.example.domain;

public enum TimePreset {
    NOW("Agora", 0),
    MIN_15("-15m", 15),
    MIN_30("-30m", 30),
    MIN_45("-45m", 45),
    MIN_60("-1h", 60),
    EXACT("Exato", null);

    private final String label;
    private final Integer minutesAgo;

    TimePreset(String label, Integer minutesAgo) {
        this.label = label;
        this.minutesAgo = minutesAgo;
    }

    public String getLabel() {
        return label;
    }

    public Integer getMinutesAgo() {
        return minutesAgo;
    }
}
