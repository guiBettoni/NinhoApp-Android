package com.example.model;

import java.util.Collections;
import java.util.List;

public final class RelayEnvelope {
    private final String kind; // "event" | "settings" | "snapshot" | "reset"
    private final String senderId;
    private final BabyEvent event;
    private final FamilySettings settings;
    private final List<BabyEvent> events;

    public RelayEnvelope(
            String kind,
            String senderId,
            BabyEvent event,
            FamilySettings settings,
            List<BabyEvent> events
    ) {
        this.kind = kind;
        this.senderId = senderId;
        this.event = event;
        this.settings = settings;
        this.events = events;
    }

    public String getKind() { return kind; }
    public String getSenderId() { return senderId; }
    public BabyEvent getEvent() { return event; }
    public FamilySettings getSettings() { return settings; }
    public List<BabyEvent> getEvents() { return events != null ? events : Collections.emptyList(); }
}
