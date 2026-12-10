package com.example.model;

import java.util.Objects;

public final class MedicationConfig {
    private final String id;
    private final String name;
    private final String dosage;
    private final MedicationFrequency frequency;
    private final int intervalHours;
    private final boolean archived;

    public MedicationConfig(
            String id,
            String name,
            String dosage,
            MedicationFrequency frequency,
            int intervalHours,
            boolean archived
    ) {
        this.id = id;
        this.name = name;
        this.dosage = dosage;
        this.frequency = frequency != null ? frequency : MedicationFrequency.ONCE;
        this.intervalHours = intervalHours;
        this.archived = archived;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDosage() {
        return dosage;
    }

    public MedicationFrequency getFrequency() {
        return frequency;
    }

    public int getIntervalHours() {
        return intervalHours;
    }

    public boolean isArchived() {
        return archived;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MedicationConfig)) return false;
        MedicationConfig that = (MedicationConfig) o;
        return intervalHours == that.intervalHours
                && archived == that.archived
                && Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(dosage, that.dosage)
                && frequency == that.frequency;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, dosage, frequency, intervalHours, archived);
    }
}
