package com.example.domain;

import com.example.model.BabyCareConstants;
import com.example.model.BabyEvent;
import com.example.model.FamilyProfile;
import com.example.model.FamilySettings;
import com.example.model.MedicationConfig;
import com.example.model.ParentRole;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

public final class Validators {
    private static final AtomicInteger SEQUENCE = new AtomicInteger(0);
    private static final Pattern BIRTH_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private Validators() {}

    public static String createDeterministicId(String prefix, ParentRole actor) {
        int seq = SEQUENCE.updateAndGet(i -> (i + 1) % 10_000);
        String roleTag = actor == ParentRole.PAI ? "p" : (actor == ParentRole.MAE ? "m" : "x");
        long ts = System.currentTimeMillis();
        String entropy = UUID.randomUUID().toString().substring(0, 8);
        return prefix + "_" + roleTag + "_" + ts + "_" + seq + "_" + entropy;
    }

    public static Integer sanitizePositiveInt(Integer value, int min, int max) {
        if (value == null) return null;
        return (value >= min && value <= max) ? value : null;
    }

    public static BabyEvent sanitizeEvent(BabyEvent ev) {
        if (ev == null || ev.getId() == null || ev.getId().trim().length() < 3) return null;
        if (ev.getTimestamp() <= 946_684_800_000L) return null;
        long updatedAt = ev.getUpdatedAt() > 946_684_800_000L ? ev.getUpdatedAt() : ev.getTimestamp();
        String tsIso = isBlank(ev.getTimestampIso()) ? TimeUtils.toIsoString(ev.getTimestamp()) : ev.getTimestampIso();
        String upIso = isBlank(ev.getUpdatedAtIso()) ? TimeUtils.toIsoString(updatedAt) : ev.getUpdatedAtIso();

        return ev.toBuilder()
                .id(ev.getId().trim())
                .timestampIso(tsIso)
                .updatedAt(updatedAt)
                .updatedAtIso(upIso)
                .durationMinutes(sanitizePositiveInt(ev.getDurationMinutes(), 1, 1440))
                .volumeMl(sanitizePositiveInt(ev.getVolumeMl(), 1, 1000))
                .medId(trimOrNull(ev.getMedId(), 120))
                .medName(trimOrNull(ev.getMedName(), 60))
                .medDosage(trimOrNull(ev.getMedDosage(), 60))
                .medDoseNumber(sanitizePositiveInt(ev.getMedDoseNumber(), 1, 12))
                .medDrops(sanitizePositiveInt(ev.getMedDrops(), 1, 100))
                .note(trimOrNull(ev.getNote(), 240))
                .occurrenceTitle(trimOrNull(ev.getOccurrenceTitle(), 100))
                .occurrenceTag(trimOrNull(ev.getOccurrenceTag(), 60))
                .occurrencePhoto(trimOrNull(ev.getOccurrencePhoto(), 180_000))
                .occurrenceUpdatesJson(trimOrNull(ev.getOccurrenceUpdatesJson(), 1_000_000))
                .build();
    }

    public static MedicationConfig sanitizeMedicationConfig(MedicationConfig med) {
        if (med == null) return null;
        String cleanId = med.getId() != null ? med.getId().trim() : "";
        String cleanName = med.getName() != null ? clampLen(med.getName().trim(), 50) : "";
        if (cleanId.isEmpty() || cleanName.isEmpty()) return null;
        String dosage = med.getDosage() != null ? clampLen(med.getDosage().trim(), 50) : "";
        if (dosage.isEmpty()) dosage = "Conforme orientação";
        int interval = Math.max(1, Math.min(24, med.getIntervalHours()));
        return new MedicationConfig(cleanId, cleanName, dosage, med.getFrequency(), interval, med.isArchived());
    }

    public static FamilySettings normalizeSettings(FamilySettings raw) {
        List<MedicationConfig> validMeds = new ArrayList<>();
        if (raw != null && raw.getMedications() != null) {
            for (MedicationConfig m : raw.getMedications()) {
                MedicationConfig clean = sanitizeMedicationConfig(m);
                if (clean != null) validMeds.add(clean);
            }
        }

        Integer intervalObj = raw != null ? raw.getFeedingIntervalMinutes() : null;
        Integer validInterval = sanitizePositiveInt(
                intervalObj,
                BabyCareConstants.MIN_CUSTOM_INTERVAL_MIN,
                BabyCareConstants.MAX_CUSTOM_INTERVAL_MIN
        );
        int feedingInterval = validInterval != null ? validInterval : BabyCareConstants.DEFAULT_FEEDING_INTERVAL_MIN;
        long updatedAt = (raw != null && raw.getUpdatedAt() >= 0L) ? raw.getUpdatedAt() : 0L;
        String updatedAtIso = (raw != null && !isBlank(raw.getUpdatedAtIso()))
                ? raw.getUpdatedAtIso()
                : TimeUtils.toIsoString(updatedAt > 0L ? updatedAt : System.currentTimeMillis());

        return new FamilySettings.Builder()
                .feedingIntervalMinutes(feedingInterval)
                .luftalIntervalHours(raw != null && raw.getLuftalIntervalHours() == 6 ? 6 : 8)
                .medications(validMeds)
                .snoozeUntil(raw != null ? raw.getSnoozeUntil() : null)
                .activeFeedingStart(raw != null ? raw.getActiveFeedingStart() : null)
                .activeFeedingType(raw != null ? raw.getActiveFeedingType() : null)
                .activeFeedingBy(raw != null ? raw.getActiveFeedingBy() : null)
                .activeSleepStart(raw != null ? raw.getActiveSleepStart() : null)
                .activeSleepBy(raw != null ? raw.getActiveSleepBy() : null)
                .updatedAt(updatedAt)
                .updatedAtIso(updatedAtIso)
                .build();
    }

    public static FamilyProfile validateProfile(FamilyProfile profile) {
        if (profile == null || profile.getRole() == null || profile.getFamilyCode() == null) return null;
        String cleanCode = profile.getFamilyCode().trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "");
        if (cleanCode.length() < 3) return null;
        String cleanBirthDate = null;
        if (profile.getBirthDate() != null) {
            String bd = profile.getBirthDate().trim();
            if (BIRTH_DATE_PATTERN.matcher(bd).matches()) cleanBirthDate = bd;
        }
        String babyName = profile.getBabyName() != null ? clampLen(profile.getBabyName().trim(), 40) : "";
        if (babyName.isEmpty()) return null;
        return new FamilyProfile(profile.getRole(), cleanCode, babyName, cleanBirthDate);
    }

    public static boolean shouldAcceptIncoming(
            long existingUpdatedAt,
            long incomingUpdatedAt,
            String existingIso,
            String incomingIso
    ) {
        if (incomingUpdatedAt > existingUpdatedAt) return true;
        if (incomingUpdatedAt < existingUpdatedAt) return false;
        if (!isBlank(incomingIso) && !isBlank(existingIso) && incomingIso.compareTo(existingIso) > 0) {
            return true;
        }
        return false;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String trimOrNull(String s, int maxLen) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        return clampLen(t, maxLen);
    }

    private static String clampLen(String s, int maxLen) {
        return s.length() > maxLen ? s.substring(0, maxLen) : s;
    }
}
