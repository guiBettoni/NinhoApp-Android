package com.example.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class BackupPayload {
    private final int version;
    private final long exportedAt;
    private final String exportedAtIso;
    private final String familyCode;
    private final FamilySettings settings;
    private final List<BabyEvent> events;

    public BackupPayload(
            int version,
            long exportedAt,
            String exportedAtIso,
            String familyCode,
            FamilySettings settings,
            List<BabyEvent> events
    ) {
        this.version = version;
        this.exportedAt = exportedAt;
        this.exportedAtIso = exportedAtIso;
        this.familyCode = familyCode;
        this.settings = settings;
        this.events = events != null ? Collections.unmodifiableList(new ArrayList<>(events)) : Collections.emptyList();
    }

    public int getVersion() { return version; }
    public long getExportedAt() { return exportedAt; }
    public String getExportedAtIso() { return exportedAtIso; }
    public String getFamilyCode() { return familyCode; }
    public FamilySettings getSettings() { return settings; }
    public List<BabyEvent> getEvents() { return events; }
}
