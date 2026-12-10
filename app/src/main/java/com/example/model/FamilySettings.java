package com.example.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class FamilySettings {
    private final int feedingIntervalMinutes;
    private final int luftalIntervalHours;
    private final List<MedicationConfig> medications;
    private final Long snoozeUntil;
    private final Long activeFeedingStart;
    private final FeedingType activeFeedingType;
    private final ParentRole activeFeedingBy;
    private final Long activeSleepStart;
    private final ParentRole activeSleepBy;
    private final long updatedAt;
    private final String updatedAtIso;

    private FamilySettings(Builder b) {
        this.feedingIntervalMinutes = b.feedingIntervalMinutes;
        this.luftalIntervalHours = b.luftalIntervalHours;
        this.medications = Collections.unmodifiableList(new ArrayList<>(b.medications));
        this.snoozeUntil = b.snoozeUntil;
        this.activeFeedingStart = b.activeFeedingStart;
        this.activeFeedingType = b.activeFeedingType;
        this.activeFeedingBy = b.activeFeedingBy;
        this.activeSleepStart = b.activeSleepStart;
        this.activeSleepBy = b.activeSleepBy;
        this.updatedAt = b.updatedAt;
        this.updatedAtIso = b.updatedAtIso;
    }

    public static FamilySettings defaults() {
        return new Builder().build();
    }

    public int getFeedingIntervalMinutes() { return feedingIntervalMinutes; }
    public int getLuftalIntervalHours() { return luftalIntervalHours; }
    public List<MedicationConfig> getMedications() { return medications; }
    public Long getSnoozeUntil() { return snoozeUntil; }
    public Long getActiveFeedingStart() { return activeFeedingStart; }
    public FeedingType getActiveFeedingType() { return activeFeedingType; }
    public ParentRole getActiveFeedingBy() { return activeFeedingBy; }
    public Long getActiveSleepStart() { return activeSleepStart; }
    public ParentRole getActiveSleepBy() { return activeSleepBy; }
    public long getUpdatedAt() { return updatedAt; }
    public String getUpdatedAtIso() { return updatedAtIso; }

    public Builder toBuilder() {
        return new Builder()
                .feedingIntervalMinutes(feedingIntervalMinutes)
                .luftalIntervalHours(luftalIntervalHours)
                .medications(medications)
                .snoozeUntil(snoozeUntil)
                .activeFeedingStart(activeFeedingStart)
                .activeFeedingType(activeFeedingType)
                .activeFeedingBy(activeFeedingBy)
                .activeSleepStart(activeSleepStart)
                .activeSleepBy(activeSleepBy)
                .updatedAt(updatedAt)
                .updatedAtIso(updatedAtIso);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FamilySettings)) return false;
        FamilySettings that = (FamilySettings) o;
        return feedingIntervalMinutes == that.feedingIntervalMinutes
                && luftalIntervalHours == that.luftalIntervalHours
                && updatedAt == that.updatedAt
                && Objects.equals(medications, that.medications)
                && Objects.equals(snoozeUntil, that.snoozeUntil)
                && Objects.equals(activeFeedingStart, that.activeFeedingStart)
                && activeFeedingType == that.activeFeedingType
                && activeFeedingBy == that.activeFeedingBy
                && Objects.equals(activeSleepStart, that.activeSleepStart)
                && activeSleepBy == that.activeSleepBy
                && Objects.equals(updatedAtIso, that.updatedAtIso);
    }

    @Override
    public int hashCode() {
        return Objects.hash(feedingIntervalMinutes, medications, snoozeUntil,
                activeFeedingStart, activeSleepStart, updatedAt);
    }

    public static final class Builder {
        private int feedingIntervalMinutes = BabyCareConstants.DEFAULT_FEEDING_INTERVAL_MIN;
        private int luftalIntervalHours = BabyCareConstants.DEFAULT_LUFTAL_INTERVAL_HOURS;
        private List<MedicationConfig> medications = new ArrayList<>();
        private Long snoozeUntil;
        private Long activeFeedingStart;
        private FeedingType activeFeedingType;
        private ParentRole activeFeedingBy;
        private Long activeSleepStart;
        private ParentRole activeSleepBy;
        private long updatedAt = 0L;
        private String updatedAtIso = "";

        public Builder feedingIntervalMinutes(int val) { this.feedingIntervalMinutes = val; return this; }
        public Builder luftalIntervalHours(int val) { this.luftalIntervalHours = val; return this; }
        public Builder medications(List<MedicationConfig> val) {
            this.medications = val != null ? new ArrayList<>(val) : new ArrayList<>();
            return this;
        }
        public Builder snoozeUntil(Long val) { this.snoozeUntil = val; return this; }
        public Builder activeFeedingStart(Long val) { this.activeFeedingStart = val; return this; }
        public Builder activeFeedingType(FeedingType val) { this.activeFeedingType = val; return this; }
        public Builder activeFeedingBy(ParentRole val) { this.activeFeedingBy = val; return this; }
        public Builder activeSleepStart(Long val) { this.activeSleepStart = val; return this; }
        public Builder activeSleepBy(ParentRole val) { this.activeSleepBy = val; return this; }
        public Builder updatedAt(long val) { this.updatedAt = val; return this; }
        public Builder updatedAtIso(String val) { this.updatedAtIso = val != null ? val : ""; return this; }

        public FamilySettings build() {
            return new FamilySettings(this);
        }
    }
}
