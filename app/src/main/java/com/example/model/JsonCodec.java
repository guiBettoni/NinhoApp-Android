package com.example.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class JsonCodec {
    private JsonCodec() {}

    public static JSONObject profileToJson(FamilyProfile p) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("role", p.getRole().getLabel());
        obj.put("familyCode", p.getFamilyCode());
        obj.put("babyName", p.getBabyName());
        if (p.getBirthDate() != null) obj.put("birthDate", p.getBirthDate());
        return obj;
    }

    public static FamilyProfile profileFromJson(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(raw);
            ParentRole role = ParentRole.fromWire(optStringOrNull(obj, "role"));
            if (role == null) return null;
            String code = optStringOrNull(obj, "familyCode");
            if (code == null) return null;
            String babyName = obj.optString("babyName", "");
            String birthDate = optStringOrNull(obj, "birthDate");
            return new FamilyProfile(role, code, babyName, birthDate);
        } catch (Exception e) {
            return null;
        }
    }

    public static JSONObject medicationToJson(MedicationConfig m) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", m.getId());
        obj.put("name", m.getName());
        obj.put("dosage", m.getDosage());
        obj.put("frequency", m.getFrequency().getWireName());
        obj.put("intervalHours", m.getIntervalHours());
        obj.put("archived", m.isArchived());
        return obj;
    }

    public static MedicationConfig medicationFromJson(JSONObject obj) {
        if (obj == null) return null;
        String id = optStringOrNull(obj, "id");
        String name = optStringOrNull(obj, "name");
        if (id == null || name == null) return null;
        String dosage = obj.optString("dosage", "Conforme orientação");
        MedicationFrequency freq = MedicationFrequency.fromWire(optStringOrNull(obj, "frequency"));
        int interval = obj.optInt("intervalHours", freq.getDefaultIntervalHours());
        boolean archived = obj.optBoolean("archived", false);
        return new MedicationConfig(id, name, dosage, freq, interval, archived);
    }

    public static JSONObject settingsToJson(FamilySettings s) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("feedingIntervalMinutes", s.getFeedingIntervalMinutes());
        obj.put("luftalIntervalHours", s.getLuftalIntervalHours());
        JSONArray medsArr = new JSONArray();
        for (MedicationConfig m : s.getMedications()) {
            medsArr.put(medicationToJson(m));
        }
        obj.put("medications", medsArr);
        if (s.getSnoozeUntil() != null) obj.put("snoozeUntil", s.getSnoozeUntil());
        if (s.getActiveFeedingStart() != null) obj.put("activeFeedingStart", s.getActiveFeedingStart());
        if (s.getActiveFeedingType() != null) obj.put("activeFeedingType", s.getActiveFeedingType().getWireName());
        if (s.getActiveFeedingBy() != null) obj.put("activeFeedingBy", s.getActiveFeedingBy().getLabel());
        if (s.getActiveSleepStart() != null) obj.put("activeSleepStart", s.getActiveSleepStart());
        if (s.getActiveSleepBy() != null) obj.put("activeSleepBy", s.getActiveSleepBy().getLabel());
        obj.put("updatedAt", s.getUpdatedAt());
        obj.put("updatedAtIso", s.getUpdatedAtIso());
        return obj;
    }

    public static FamilySettings settingsFromJson(JSONObject obj) {
        if (obj == null) return null;
        FamilySettings.Builder b = new FamilySettings.Builder()
                .feedingIntervalMinutes(obj.optInt("feedingIntervalMinutes", BabyCareConstants.DEFAULT_FEEDING_INTERVAL_MIN))
                .luftalIntervalHours(obj.optInt("luftalIntervalHours", BabyCareConstants.DEFAULT_LUFTAL_INTERVAL_HOURS))
                .updatedAt(obj.optLong("updatedAt", 0L))
                .updatedAtIso(obj.optString("updatedAtIso", ""));

        JSONArray medsArr = obj.optJSONArray("medications");
        if (medsArr != null) {
            List<MedicationConfig> meds = new ArrayList<>();
            for (int i = 0; i < medsArr.length(); i++) {
                MedicationConfig m = medicationFromJson(medsArr.optJSONObject(i));
                if (m != null) meds.add(m);
            }
            b.medications(meds);
        }

        if (obj.has("snoozeUntil") && !obj.isNull("snoozeUntil")) {
            b.snoozeUntil(obj.optLong("snoozeUntil"));
        }
        if (obj.has("activeFeedingStart") && !obj.isNull("activeFeedingStart")) {
            b.activeFeedingStart(obj.optLong("activeFeedingStart"));
        }
        b.activeFeedingType(FeedingType.fromWire(optStringOrNull(obj, "activeFeedingType")));
        b.activeFeedingBy(ParentRole.fromWire(optStringOrNull(obj, "activeFeedingBy")));
        if (obj.has("activeSleepStart") && !obj.isNull("activeSleepStart")) {
            b.activeSleepStart(obj.optLong("activeSleepStart"));
        }
        b.activeSleepBy(ParentRole.fromWire(optStringOrNull(obj, "activeSleepBy")));
        return b.build();
    }

    public static FamilySettings settingsFromString(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        try {
            return settingsFromJson(new JSONObject(raw));
        } catch (Exception e) {
            return null;
        }
    }

    public static JSONObject eventToJson(BabyEvent ev) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", ev.getId());
        obj.put("category", ev.getCategory().getWireName());
        obj.put("timestamp", ev.getTimestamp());
        obj.put("timestampIso", ev.getTimestampIso());
        obj.put("createdBy", ev.getCreatedBy().getLabel());
        obj.put("updatedAt", ev.getUpdatedAt());
        obj.put("updatedAtIso", ev.getUpdatedAtIso());
        obj.put("deleted", ev.isDeleted());
        if (ev.getFeedingType() != null) obj.put("feedingType", ev.getFeedingType().getWireName());
        if (ev.getDurationMinutes() != null) obj.put("durationMinutes", ev.getDurationMinutes());
        if (ev.getVolumeMl() != null) obj.put("volumeMl", ev.getVolumeMl());
        if (ev.getPumpSide() != null) obj.put("pumpSide", ev.getPumpSide().getWireName());
        if (ev.getDiaperType() != null) obj.put("diaperType", ev.getDiaperType().getWireName());
        if (ev.getMedId() != null) obj.put("medId", ev.getMedId());
        if (ev.getMedName() != null) obj.put("medName", ev.getMedName());
        if (ev.getMedDosage() != null) obj.put("medDosage", ev.getMedDosage());
        if (ev.getMedDoseNumber() != null) obj.put("medDoseNumber", ev.getMedDoseNumber());
        if (ev.getMedDrops() != null) obj.put("medDrops", ev.getMedDrops());
        if (ev.getNote() != null) obj.put("note", ev.getNote());
        if (ev.getOccurrenceTitle() != null) obj.put("occurrenceTitle", ev.getOccurrenceTitle());
        if (ev.getOccurrenceTag() != null) obj.put("occurrenceTag", ev.getOccurrenceTag());
        obj.put("showToPediatrician", ev.isShowToPediatrician());
        if (ev.getOccurrencePhoto() != null) obj.put("occurrencePhoto", ev.getOccurrencePhoto());
        if (ev.getOccurrenceUpdatesJson() != null) {
            obj.put("occurrenceUpdates", new JSONArray(ev.getOccurrenceUpdatesJson()));
        }
        return obj;
    }

    public static BabyEvent eventFromJson(JSONObject obj) {
        if (obj == null) return null;
        String id = optStringOrNull(obj, "id");
        EventCategory cat = EventCategory.fromWire(optStringOrNull(obj, "category"));
        ParentRole actor = ParentRole.fromWire(optStringOrNull(obj, "createdBy"));
        if (id == null || cat == null || actor == null) return null;

        BabyEvent.Builder b = new BabyEvent.Builder()
                .id(id)
                .category(cat)
                .timestamp(obj.optLong("timestamp", 0L))
                .timestampIso(obj.optString("timestampIso", ""))
                .createdBy(actor)
                .updatedAt(obj.optLong("updatedAt", 0L))
                .updatedAtIso(obj.optString("updatedAtIso", ""))
                .deleted(obj.optBoolean("deleted", false))
                .feedingType(FeedingType.fromWire(optStringOrNull(obj, "feedingType")))
                .pumpSide(PumpSide.fromWire(optStringOrNull(obj, "pumpSide")))
                .diaperType(DiaperType.fromWire(optStringOrNull(obj, "diaperType")))
                .medId(optStringOrNull(obj, "medId"))
                .medName(optStringOrNull(obj, "medName"))
                .medDosage(optStringOrNull(obj, "medDosage"))
                .note(optStringOrNull(obj, "note"))
                .occurrenceTitle(optStringOrNull(obj, "occurrenceTitle"))
                .occurrenceTag(optStringOrNull(obj, "occurrenceTag"))
                .showToPediatrician(obj.optBoolean("showToPediatrician", false))
                .occurrencePhoto(optStringOrNull(obj, "occurrencePhoto"));

        JSONArray occurrenceUpdates = obj.optJSONArray("occurrenceUpdates");
        if (occurrenceUpdates != null) b.occurrenceUpdatesJson(occurrenceUpdates.toString());

        if (obj.has("durationMinutes") && !obj.isNull("durationMinutes")) {
            b.durationMinutes(obj.optInt("durationMinutes"));
        }
        if (obj.has("volumeMl") && !obj.isNull("volumeMl")) {
            b.volumeMl(obj.optInt("volumeMl"));
        }
        if (obj.has("medDoseNumber") && !obj.isNull("medDoseNumber")) {
            b.medDoseNumber(obj.optInt("medDoseNumber"));
        }
        if (obj.has("medDrops") && !obj.isNull("medDrops")) {
            b.medDrops(obj.optInt("medDrops"));
        }
        return b.build();
    }

    public static String relayEnvelopeToString(RelayEnvelope env) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("kind", env.getKind());
        obj.put("senderId", env.getSenderId());
        if (env.getEvent() != null) obj.put("event", eventToJson(env.getEvent()));
        if (env.getSettings() != null) obj.put("settings", settingsToJson(env.getSettings()));
        if (env.getEvents() != null && !env.getEvents().isEmpty()) {
            JSONArray arr = new JSONArray();
            for (BabyEvent ev : env.getEvents()) {
                arr.put(eventToJson(ev));
            }
            obj.put("events", arr);
        }
        return obj.toString();
    }

    public static RelayEnvelope relayEnvelopeFromString(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(raw);
            String kind = optStringOrNull(obj, "kind");
            String senderId = optStringOrNull(obj, "senderId");
            if (kind == null || senderId == null) return null;
            BabyEvent ev = eventFromJson(obj.optJSONObject("event"));
            FamilySettings settings = settingsFromJson(obj.optJSONObject("settings"));
            List<BabyEvent> events = new ArrayList<>();
            JSONArray arr = obj.optJSONArray("events");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    BabyEvent parsed = eventFromJson(arr.optJSONObject(i));
                    if (parsed != null) events.add(parsed);
                }
            }
            return new RelayEnvelope(kind, senderId, ev, settings, events.isEmpty() ? null : events);
        } catch (Exception e) {
            return null;
        }
    }

    public static String backupPayloadToString(BackupPayload payload) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("version", payload.getVersion());
        obj.put("exportedAt", payload.getExportedAt());
        obj.put("exportedAtIso", payload.getExportedAtIso());
        obj.put("familyCode", payload.getFamilyCode());
        obj.put("settings", settingsToJson(payload.getSettings()));
        JSONArray arr = new JSONArray();
        for (BabyEvent ev : payload.getEvents()) {
            arr.put(eventToJson(ev));
        }
        obj.put("events", arr);
        return obj.toString(2);
    }

    public static BackupPayload backupPayloadFromString(String raw) throws JSONException {
        JSONObject obj = new JSONObject(raw);
        int version = obj.optInt("version", 2);
        long exportedAt = obj.optLong("exportedAt", System.currentTimeMillis());
        String exportedAtIso = obj.optString("exportedAtIso", "");
        String familyCode = obj.optString("familyCode", "");
        FamilySettings settings = settingsFromJson(obj.optJSONObject("settings"));
        List<BabyEvent> events = new ArrayList<>();
        JSONArray arr = obj.optJSONArray("events");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                BabyEvent parsed = eventFromJson(arr.optJSONObject(i));
                if (parsed != null) events.add(parsed);
            }
        }
        return new BackupPayload(version, exportedAt, exportedAtIso, familyCode, settings, events);
    }

    private static String optStringOrNull(JSONObject obj, String key) {
        if (!obj.has(key) || obj.isNull(key)) return null;
        String val = obj.optString(key, "");
        return val.isEmpty() ? null : val;
    }
}
