package com.example.domain;

import com.example.model.BabyEvent;
import com.example.model.DiaperType;
import com.example.model.EventCategory;
import com.example.model.FamilySettings;
import com.example.model.FeedingType;
import com.example.model.MedicationConfig;
import com.example.model.MedicationFrequency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ReportService {
    private ReportService() {}

    public static final class DaySummaryStats {
        public final String dateKey;
        public final List<BabyEvent> feedings;
        public final List<BabyEvent> sleeps;
        public final List<BabyEvent> pumpings;
        public final List<BabyEvent> medications;
        public final List<BabyEvent> diapers;
        public final int totalFeedings;
        public final int breastFeedingsCount;
        public final int bottleFeedingsCount;
        public final int bottleOfferedMl;
        public final int formulaMl;
        public final int breastMilkBottleMl;
        public final int pumpedMl;
        public final int totalSleepMinutes;
        public final Integer avgIntervalMinutes;
        public final int xixiCount;
        public final int cocoCount;

        public DaySummaryStats(
                String dateKey,
                List<BabyEvent> feedings,
                List<BabyEvent> sleeps,
                List<BabyEvent> pumpings,
                List<BabyEvent> medications,
                List<BabyEvent> diapers,
                int totalFeedings,
                int breastFeedingsCount,
                int bottleFeedingsCount,
                int bottleOfferedMl,
                int formulaMl,
                int breastMilkBottleMl,
                int pumpedMl,
                int totalSleepMinutes,
                Integer avgIntervalMinutes,
                int xixiCount,
                int cocoCount
        ) {
            this.dateKey = dateKey;
            this.feedings = feedings;
            this.sleeps = sleeps;
            this.pumpings = pumpings;
            this.medications = medications;
            this.diapers = diapers;
            this.totalFeedings = totalFeedings;
            this.breastFeedingsCount = breastFeedingsCount;
            this.bottleFeedingsCount = bottleFeedingsCount;
            this.bottleOfferedMl = bottleOfferedMl;
            this.formulaMl = formulaMl;
            this.breastMilkBottleMl = breastMilkBottleMl;
            this.pumpedMl = pumpedMl;
            this.totalSleepMinutes = totalSleepMinutes;
            this.avgIntervalMinutes = avgIntervalMinutes;
            this.xixiCount = xixiCount;
            this.cocoCount = cocoCount;
        }
    }

    public static DaySummaryStats computeDaySummary(List<BabyEvent> allEvents, String dateKey) {
        List<BabyEvent> dayEvents = new ArrayList<>();
        for (BabyEvent ev : allEvents) {
            if (!ev.isDeleted() && TimeUtils.getDateKey(ev.getTimestamp()).equals(dateKey)) {
                dayEvents.add(ev);
            }
        }
        dayEvents.sort(Comparator.comparingLong(BabyEvent::getTimestamp));

        List<BabyEvent> feedings = new ArrayList<>();
        List<BabyEvent> sleeps = new ArrayList<>();
        List<BabyEvent> pumpings = new ArrayList<>();
        List<BabyEvent> medications = new ArrayList<>();
        List<BabyEvent> diapers = new ArrayList<>();

        for (BabyEvent ev : dayEvents) {
            switch (ev.getCategory()) {
                case FEEDING: feedings.add(ev); break;
                case SLEEP: sleeps.add(ev); break;
                case PUMPING: pumpings.add(ev); break;
                case MEDICATION: medications.add(ev); break;
                case DIAPER: diapers.add(ev); break;
            }
        }

        int breastCount = 0;
        int bottleCount = 0;
        int formulaMl = 0;
        int breastMilkBottleMl = 0;

        for (BabyEvent f : feedings) {
            FeedingType ft = f.getFeedingType();
            if (ft == FeedingType.FORMULA || ft == FeedingType.LEITE_MATERNO_MAMADEIRA) {
                bottleCount++;
                int ml = f.getVolumeMl() != null ? f.getVolumeMl() : 0;
                if (ft == FeedingType.FORMULA) formulaMl += ml;
                else breastMilkBottleMl += ml;
            } else {
                breastCount++;
            }
        }

        int bottleOfferedMl = formulaMl + breastMilkBottleMl;
        int pumpedMl = 0;
        for (BabyEvent p : pumpings) {
            pumpedMl += p.getVolumeMl() != null ? p.getVolumeMl() : 0;
        }
        int totalSleepMinutes = 0;
        for (BabyEvent s : sleeps) {
            totalSleepMinutes += s.getDurationMinutes() != null ? s.getDurationMinutes() : 0;
        }

        Integer avgIntervalMinutes = null;
        if (feedings.size() >= 2) {
            long totalDiff = 0L;
            for (int i = 1; i < feedings.size(); i++) {
                totalDiff += feedings.get(i).getTimestamp() - feedings.get(i - 1).getTimestamp();
            }
            avgIntervalMinutes = (int) Math.round((double) totalDiff / (feedings.size() - 1) / 60_000.0);
        }

        int xixiCount = 0;
        int cocoCount = 0;
        for (BabyEvent d : diapers) {
            DiaperType dt = d.getDiaperType();
            if (dt == DiaperType.XIXI) xixiCount++;
            else if (dt == DiaperType.COCO) cocoCount++;
            else if (dt == DiaperType.AMBOS) {
                xixiCount++;
                cocoCount++;
            }
        }

        return new DaySummaryStats(
                dateKey, feedings, sleeps, pumpings, medications, diapers,
                feedings.size(), breastCount, bottleCount, bottleOfferedMl,
                formulaMl, breastMilkBottleMl, pumpedMl, totalSleepMinutes,
                avgIntervalMinutes, xixiCount, cocoCount
        );
    }

    public static String buildPediatricianReportText(
            DaySummaryStats summary,
            FamilySettings settings,
            String babyName
    ) {
        String dateLabel = TimeUtils.formatDateBR(summary.dateKey);
        List<String> lines = new ArrayList<>();

        lines.add("*Resumo Diário — " + babyName + " (" + dateLabel + ")*");
        lines.add("");

        lines.add("*Mamadas (" + summary.totalFeedings + ")*");
        lines.add("• Peito: " + summary.breastFeedingsCount + " | Mamadeira: " + summary.bottleFeedingsCount);
        if (summary.bottleOfferedMl > 0) {
            lines.add("• Oferecido na mamadeira: " + summary.bottleOfferedMl
                    + " mL (Leite materno: " + summary.breastMilkBottleMl
                    + " mL | Fórmula: " + summary.formulaMl + " mL)");
        } else {
            lines.add("• Oferecido na mamadeira: 0 mL");
        }
        String avgLabel = summary.avgIntervalMinutes != null
                ? TimeUtils.formatDurationHuman(summary.avgIntervalMinutes * 60_000L)
                : "—";
        lines.add("• Intervalo médio entre mamadas: " + avgLabel);

        for (BabyEvent f : summary.feedings) {
            StringBuilder row = new StringBuilder("  - ")
                    .append(TimeUtils.formatTimeHM(f.getTimestamp()))
                    .append(" ")
                    .append(f.getFeedingType() != null ? f.getFeedingType().getWireName() : "");
            if (f.getDurationMinutes() != null) row.append(" · ").append(f.getDurationMinutes()).append(" min");
            if (f.getVolumeMl() != null) row.append(" · ").append(f.getVolumeMl()).append(" mL");
            lines.add(row.toString());
        }

        lines.add("");
        lines.add("*Sono*");
        String sleepLabel = summary.totalSleepMinutes > 0
                ? TimeUtils.formatDurationHuman(summary.totalSleepMinutes * 60_000L)
                : "0 min";
        lines.add("• Total dormido: " + sleepLabel + " (" + summary.sleeps.size() + " sonecas/blocos)");

        lines.add("");
        lines.add("*Ordenha / Extração*");
        lines.add("• Total extraído na ordenha: " + summary.pumpedMl + " mL (" + summary.pumpings.size() + "x)");
        for (BabyEvent p : summary.pumpings) {
            String side = p.getPumpSide() != null ? p.getPumpSide().getWireName() : "—";
            int ml = p.getVolumeMl() != null ? p.getVolumeMl() : 0;
            lines.add("  - " + TimeUtils.formatTimeHM(p.getTimestamp()) + " · Lado " + side + " · " + ml + " mL");
        }

        lines.add("");
        lines.add("*Fraldas*");
        lines.add("• Xixi: " + summary.xixiCount + " | Cocô: " + summary.cocoCount);

        lines.add("");
        lines.add("*Medicamentos*");
        List<MedicationConfig> activeMeds = MedicationService.getActiveMedications(settings);
        Set<String> matchedIds = new HashSet<>();

        for (MedicationConfig med : activeMeds) {
            List<BabyEvent> doses = new ArrayList<>();
            for (BabyEvent ev : summary.medications) {
                if (MedicationService.doesEventMatchMedication(ev, med)) {
                    doses.add(ev);
                    matchedIds.add(ev.getId());
                }
            }
            doses.sort(Comparator.comparingLong(BabyEvent::getTimestamp));

            if (doses.isEmpty()) {
                lines.add("• " + med.getName() + " (" + med.getDosage() + "): Não administrado");
            } else if (med.getFrequency() == MedicationFrequency.ONCE) {
                BabyEvent first = doses.get(0);
                lines.add("• " + med.getName() + " (" + med.getDosage() + "): Administrado às "
                        + TimeUtils.formatTimeHM(first.getTimestamp())
                        + " (" + first.getCreatedBy().getLabel() + ")");
            } else {
                String targetStr = med.getFrequency() == MedicationFrequency.SOS
                        ? doses.size() + "x"
                        : doses.size() + "/" + med.getFrequency().getWireName().replace("x", "");
                StringBuilder times = new StringBuilder();
                for (int i = 0; i < doses.size(); i++) {
                    BabyEvent d = doses.get(i);
                    int num = d.getMedDoseNumber() != null ? d.getMedDoseNumber() : (i + 1);
                    if (i > 0) times.append(", ");
                    times.append("Dose ").append(num).append(" às ").append(TimeUtils.formatTimeHM(d.getTimestamp()));
                }
                lines.add("• " + med.getName() + " (" + med.getDosage() + " · " + targetStr + "): " + times);
            }
        }

        for (BabyEvent em : summary.medications) {
            if (!matchedIds.contains(em.getId())) {
                String name = em.getMedName() != null ? em.getMedName() : "Remédio";
                lines.add("• " + name + " às " + TimeUtils.formatTimeHM(em.getTimestamp())
                        + " (" + em.getCreatedBy().getLabel() + ")");
            }
        }

        return String.join("\n", lines);
    }
}
