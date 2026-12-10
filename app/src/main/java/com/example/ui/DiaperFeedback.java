package com.example.ui;

import com.example.model.DiaperType;

public final class DiaperFeedback {
    public final String id;
    public final DiaperType type;
    public final long expiresAt;

    public DiaperFeedback(String id, DiaperType type, long expiresAt) {
        this.id = id;
        this.type = type;
        this.expiresAt = expiresAt;
    }
}
