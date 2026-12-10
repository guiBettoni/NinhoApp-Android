package com.example.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.example.model.BabyEvent;
import com.example.model.DiaperType;
import com.example.model.EventCategory;
import com.example.model.FeedingType;
import com.example.model.ParentRole;
import com.example.model.PumpSide;

@Entity(tableName = "baby_events")
public class BabyEventEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    @NonNull
    public String familyCode = "";
    @NonNull
    public String category = "";
    public long timestamp;
    @NonNull
    public String timestampIso = "";
    @NonNull
    public String createdBy = "";
    public long updatedAt;
    @NonNull
    public String updatedAtIso = "";
    public boolean deleted;
    public String feedingType;
    public Integer durationMinutes;
    public Integer volumeMl;
    public String pumpSide;
    public String diaperType;
    public String medId;
    public String medName;
    public String medDosage;
    public Integer medDoseNumber;
    public Integer medDrops;
    public String note;
    public String occurrenceTitle;
    public String occurrenceTag;
    public boolean showToPediatrician;
    public String occurrencePhoto;
    public String occurrenceUpdatesJson;

    public BabyEvent toDomain() {
        EventCategory cat = EventCategory.fromWire(category);
        ParentRole actor = ParentRole.fromWire(createdBy);
        if (cat == null || actor == null) return null;
        return new BabyEvent.Builder()
                .id(id)
                .category(cat)
                .timestamp(timestamp)
                .timestampIso(timestampIso)
                .createdBy(actor)
                .updatedAt(updatedAt)
                .updatedAtIso(updatedAtIso)
                .deleted(deleted)
                .feedingType(FeedingType.fromWire(feedingType))
                .durationMinutes(durationMinutes)
                .volumeMl(volumeMl)
                .pumpSide(PumpSide.fromWire(pumpSide))
                .diaperType(DiaperType.fromWire(diaperType))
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
                .occurrenceUpdatesJson(occurrenceUpdatesJson)
                .build();
    }

    public static BabyEventEntity fromDomain(String familyCode, BabyEvent ev) {
        BabyEventEntity entity = new BabyEventEntity();
        entity.id = ev.getId();
        entity.familyCode = familyCode;
        entity.category = ev.getCategory().getWireName();
        entity.timestamp = ev.getTimestamp();
        entity.timestampIso = ev.getTimestampIso();
        entity.createdBy = ev.getCreatedBy().getLabel();
        entity.updatedAt = ev.getUpdatedAt();
        entity.updatedAtIso = ev.getUpdatedAtIso();
        entity.deleted = ev.isDeleted();
        entity.feedingType = ev.getFeedingType() != null ? ev.getFeedingType().getWireName() : null;
        entity.durationMinutes = ev.getDurationMinutes();
        entity.volumeMl = ev.getVolumeMl();
        entity.pumpSide = ev.getPumpSide() != null ? ev.getPumpSide().getWireName() : null;
        entity.diaperType = ev.getDiaperType() != null ? ev.getDiaperType().getWireName() : null;
        entity.medId = ev.getMedId();
        entity.medName = ev.getMedName();
        entity.medDosage = ev.getMedDosage();
        entity.medDoseNumber = ev.getMedDoseNumber();
        entity.medDrops = ev.getMedDrops();
        entity.note = ev.getNote();
        entity.occurrenceTitle = ev.getOccurrenceTitle();
        entity.occurrenceTag = ev.getOccurrenceTag();
        entity.showToPediatrician = ev.isShowToPediatrician();
        entity.occurrencePhoto = ev.getOccurrencePhoto();
        entity.occurrenceUpdatesJson = ev.getOccurrenceUpdatesJson();
        return entity;
    }
}
