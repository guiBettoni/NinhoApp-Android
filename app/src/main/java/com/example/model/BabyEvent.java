package com.example.model;

import java.util.Objects;

public final class BabyEvent {
    private final String id;
    private final EventCategory category;
    private final long timestamp;
    private final String timestampIso;
    private final ParentRole createdBy;
    private final long updatedAt;
    private final String updatedAtIso;
    private final boolean deleted;
    private final FeedingType feedingType;
    private final Integer durationMinutes;
    private final Integer volumeMl;
    private final PumpSide pumpSide;
    private final DiaperType diaperType;
    private final String medId;
    private final String medName;
    private final String medDosage;
    private final Integer medDoseNumber;
    private final Integer medDrops;
    private final String note;
    private final String occurrenceTitle;
    private final String occurrenceTag;
    private final boolean showToPediatrician;
    private final String occurrencePhoto;
    private final String occurrenceUpdatesJson;

    private BabyEvent(Builder b) {
        this.id = b.id;
        this.category = b.category;
        this.timestamp = b.timestamp;
        this.timestampIso = b.timestampIso;
        this.createdBy = b.createdBy;
        this.updatedAt = b.updatedAt;
        this.updatedAtIso = b.updatedAtIso;
        this.deleted = b.deleted;
        this.feedingType = b.feedingType;
        this.durationMinutes = b.durationMinutes;
        this.volumeMl = b.volumeMl;
        this.pumpSide = b.pumpSide;
        this.diaperType = b.diaperType;
        this.medId = b.medId;
        this.medName = b.medName;
        this.medDosage = b.medDosage;
        this.medDoseNumber = b.medDoseNumber;
        this.medDrops = b.medDrops;
        this.note = b.note;
        this.occurrenceTitle = b.occurrenceTitle;
        this.occurrenceTag = b.occurrenceTag;
        this.showToPediatrician = b.showToPediatrician;
        this.occurrencePhoto = b.occurrencePhoto;
        this.occurrenceUpdatesJson = b.occurrenceUpdatesJson;
    }

    public String getId() { return id; }
    public EventCategory getCategory() { return category; }
    public long getTimestamp() { return timestamp; }
    public String getTimestampIso() { return timestampIso; }
    public ParentRole getCreatedBy() { return createdBy; }
    public long getUpdatedAt() { return updatedAt; }
    public String getUpdatedAtIso() { return updatedAtIso; }
    public boolean isDeleted() { return deleted; }
    public FeedingType getFeedingType() { return feedingType; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public Integer getVolumeMl() { return volumeMl; }
    public PumpSide getPumpSide() { return pumpSide; }
    public DiaperType getDiaperType() { return diaperType; }
    public String getMedId() { return medId; }
    public String getMedName() { return medName; }
    public String getMedDosage() { return medDosage; }
    public Integer getMedDoseNumber() { return medDoseNumber; }
    public Integer getMedDrops() { return medDrops; }
    public String getNote() { return note; }
    public String getOccurrenceTitle() { return occurrenceTitle; }
    public String getOccurrenceTag() { return occurrenceTag; }
    public boolean isShowToPediatrician() { return showToPediatrician; }
    public String getOccurrencePhoto() { return occurrencePhoto; }
    public String getOccurrenceUpdatesJson() { return occurrenceUpdatesJson; }

    public Builder toBuilder() {
        return new Builder()
                .id(id)
                .category(category)
                .timestamp(timestamp)
                .timestampIso(timestampIso)
                .createdBy(createdBy)
                .updatedAt(updatedAt)
                .updatedAtIso(updatedAtIso)
                .deleted(deleted)
                .feedingType(feedingType)
                .durationMinutes(durationMinutes)
                .volumeMl(volumeMl)
                .pumpSide(pumpSide)
                .diaperType(diaperType)
                .medId(medId)
                .medName(medName)
                .medDosage(medDosage)
                .medDoseNumber(medDoseNumber)
                .medDrops(medDrops)
                .note(note)
                .occurrenceTitle(occurrenceTitle)
                .occurrenceTag(occurrenceTag)
                .showToPediatrician(showToPediatrician)
                .occurrencePhoto(occurrencePhoto)
                .occurrenceUpdatesJson(occurrenceUpdatesJson);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BabyEvent)) return false;
        BabyEvent that = (BabyEvent) o;
        return timestamp == that.timestamp
                && updatedAt == that.updatedAt
                && deleted == that.deleted
                && Objects.equals(id, that.id)
                && category == that.category
                && Objects.equals(timestampIso, that.timestampIso)
                && createdBy == that.createdBy
                && Objects.equals(updatedAtIso, that.updatedAtIso)
                && feedingType == that.feedingType
                && Objects.equals(durationMinutes, that.durationMinutes)
                && Objects.equals(volumeMl, that.volumeMl)
                && pumpSide == that.pumpSide
                && diaperType == that.diaperType
                && Objects.equals(medId, that.medId)
                && Objects.equals(medName, that.medName)
                && Objects.equals(medDosage, that.medDosage)
                && Objects.equals(medDoseNumber, that.medDoseNumber)
                && Objects.equals(medDrops, that.medDrops)
                && Objects.equals(note, that.note)
                && Objects.equals(occurrenceTitle, that.occurrenceTitle)
                && Objects.equals(occurrenceTag, that.occurrenceTag)
                && showToPediatrician == that.showToPediatrician
                && Objects.equals(occurrencePhoto, that.occurrencePhoto)
                && Objects.equals(occurrenceUpdatesJson, that.occurrenceUpdatesJson);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, category, timestamp, updatedAt, deleted);
    }

    public static final class Builder {
        private String id = "";
        private EventCategory category = EventCategory.FEEDING;
        private long timestamp;
        private String timestampIso = "";
        private ParentRole createdBy = ParentRole.MAE;
        private long updatedAt;
        private String updatedAtIso = "";
        private boolean deleted;
        private FeedingType feedingType;
        private Integer durationMinutes;
        private Integer volumeMl;
        private PumpSide pumpSide;
        private DiaperType diaperType;
        private String medId;
        private String medName;
        private String medDosage;
        private Integer medDoseNumber;
        private Integer medDrops;
        private String note;
        private String occurrenceTitle;
        private String occurrenceTag;
        private boolean showToPediatrician;
        private String occurrencePhoto;
        private String occurrenceUpdatesJson;

        public Builder id(String val) { this.id = val; return this; }
        public Builder category(EventCategory val) { this.category = val; return this; }
        public Builder timestamp(long val) { this.timestamp = val; return this; }
        public Builder timestampIso(String val) { this.timestampIso = val; return this; }
        public Builder createdBy(ParentRole val) { this.createdBy = val; return this; }
        public Builder updatedAt(long val) { this.updatedAt = val; return this; }
        public Builder updatedAtIso(String val) { this.updatedAtIso = val; return this; }
        public Builder deleted(boolean val) { this.deleted = val; return this; }
        public Builder feedingType(FeedingType val) { this.feedingType = val; return this; }
        public Builder durationMinutes(Integer val) { this.durationMinutes = val; return this; }
        public Builder volumeMl(Integer val) { this.volumeMl = val; return this; }
        public Builder pumpSide(PumpSide val) { this.pumpSide = val; return this; }
        public Builder diaperType(DiaperType val) { this.diaperType = val; return this; }
        public Builder medId(String val) { this.medId = val; return this; }
        public Builder medName(String val) { this.medName = val; return this; }
        public Builder medDosage(String val) { this.medDosage = val; return this; }
        public Builder medDoseNumber(Integer val) { this.medDoseNumber = val; return this; }
        public Builder medDrops(Integer val) { this.medDrops = val; return this; }
        public Builder note(String val) { this.note = val; return this; }
        public Builder occurrenceTitle(String val) { this.occurrenceTitle = val; return this; }
        public Builder occurrenceTag(String val) { this.occurrenceTag = val; return this; }
        public Builder showToPediatrician(boolean val) { this.showToPediatrician = val; return this; }
        public Builder occurrencePhoto(String val) { this.occurrencePhoto = val; return this; }
        public Builder occurrenceUpdatesJson(String val) { this.occurrenceUpdatesJson = val; return this; }

        public BabyEvent build() {
            return new BabyEvent(this);
        }
    }
}
