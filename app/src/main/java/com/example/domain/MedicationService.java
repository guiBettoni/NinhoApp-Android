package com.example.domain;

import com.example.model.BabyEvent;
import com.example.model.EventCategory;
import com.example.model.FamilySettings;
import com.example.model.MedicationConfig;
import com.example.model.MedicationFrequency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MedicationService {
    private MedicationService() {}

    public static final class MedicationDailySchedule {
        public final MedicationConfig med;
        public final List<BabyEvent> dosesToday;
        public final Integer totalExpected;
        public final Integer nextDoseNumber;
        public final Long nextTargetMs;
        public final boolean isOverdue;
        public final boolean isLockedForDay;

        public MedicationDailySchedule(
                MedicationConfig med,
                List<BabyEvent> dosesToday,
                Integer totalExpected,
                Integer nextDoseNumber,
                Long nextTargetMs,
                boolean isOverdue,
                boolean isLockedForDay
        ) {
            this.med = med;
            this.dosesToday = dosesToday;
            this.totalExpected = totalExpected;
            this.nextDoseNumber = nextDoseNumber;
            this.nextTargetMs = nextTargetMs;
            this.isOverdue = isOverdue;
            this.isLockedForDay = isLockedForDay;
        }
    }

    public static List<MedicationConfig> getActiveMedications(FamilySettings settings) {
        List<MedicationConfig> active = new ArrayList<>();
        for (MedicationConfig m : settings.getMedications()) {
            if (!m.isArchived()) active.add(m);
        }
        return active;
    }

    public static boolean doesEventMatchMedication(BabyEvent ev, MedicationConfig med) {
        if (ev.getCategory() != EventCategory.MEDICATION || ev.isDeleted()) return false;
        if (ev.getMedId() != null && !ev.getMedId().trim().isEmpty() && ev.getMedId().equals(med.getId())) {
            return true;
        }
        String evName = ev.getMedName() != null ? ev.getMedName().trim().toLowerCase(Locale.ROOT) : "";
        String medName = med.getName().trim().toLowerCase(Locale.ROOT);
        return !evName.isEmpty() && evName.equals(medName);
    }

    public static MedicationDailySchedule computeMedicationSchedule(
            MedicationConfig med,
            List<BabyEvent> todayEvents,
            long now
    ) {
        List<BabyEvent> dosesToday = new ArrayList<>();
        for (BabyEvent ev : todayEvents) {
            if (doesEventMatchMedication(ev, med)) dosesToday.add(ev);
        }
        dosesToday.sort(Comparator
                .comparingInt((BabyEvent e) -> e.getMedDoseNumber() != null ? e.getMedDoseNumber() : 0)
                .thenComparingLong(BabyEvent::getTimestamp));

        if (med.getFrequency() == MedicationFrequency.ONCE) {
            boolean done = !dosesToday.isEmpty();
            return new MedicationDailySchedule(med, dosesToday, 1, done ? null : 1, null, false, done);
        }

        if (med.getFrequency() == MedicationFrequency.SOS) {
            return new MedicationDailySchedule(med, dosesToday, null, dosesToday.size() + 1, null, false, false);
        }

        int totalExpected = 3;
        try {
            totalExpected = Integer.parseInt(med.getFrequency().getWireName().replace("x", ""));
        } catch (NumberFormatException ignored) {
        }

        int completedCount = dosesToday.size();
        Integer nextDoseNumber = completedCount < totalExpected ? completedCount + 1 : null;
        int intervalHours = med.getIntervalHours() > 0 ? med.getIntervalHours() : 8;
        long intervalMs = intervalHours * 3_600_000L;
        BabyEvent lastDose = dosesToday.isEmpty() ? null : dosesToday.get(dosesToday.size() - 1);
        Long nextTargetMs = (nextDoseNumber != null && lastDose != null)
                ? lastDose.getTimestamp() + intervalMs
                : null;

        return new MedicationDailySchedule(
                med,
                dosesToday,
                totalExpected,
                nextDoseNumber,
                nextTargetMs,
                nextTargetMs != null && now > nextTargetMs,
                completedCount >= totalExpected
        );
    }
}
