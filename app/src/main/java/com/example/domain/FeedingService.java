package com.example.domain;

import com.example.model.BabyEvent;
import com.example.model.EventCategory;
import com.example.model.FamilySettings;
import com.example.model.FeedingType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FeedingService {
    private FeedingService() {}

    public static final class FeedingCountdownState {
        public final boolean hasFeeding;
        public final long elapsedMs;
        public final Long baseTargetMs;
        public final Long effectiveTargetMs;
        public final long remainingMs;
        public final boolean isOverdue;
        public final boolean hasActiveSnooze;
        public final float progressRatio;
        public final String lastSideLabel;
        public final FeedingType suggestedNextBreast;

        public FeedingCountdownState(
                boolean hasFeeding,
                long elapsedMs,
                Long baseTargetMs,
                Long effectiveTargetMs,
                long remainingMs,
                boolean isOverdue,
                boolean hasActiveSnooze,
                float progressRatio,
                String lastSideLabel,
                FeedingType suggestedNextBreast
        ) {
            this.hasFeeding = hasFeeding;
            this.elapsedMs = elapsedMs;
            this.baseTargetMs = baseTargetMs;
            this.effectiveTargetMs = effectiveTargetMs;
            this.remainingMs = remainingMs;
            this.isOverdue = isOverdue;
            this.hasActiveSnooze = hasActiveSnooze;
            this.progressRatio = progressRatio;
            this.lastSideLabel = lastSideLabel;
            this.suggestedNextBreast = suggestedNextBreast;
        }
    }

    public static FeedingType getSuggestedNextBreast(BabyEvent latestFeeding) {
        if (latestFeeding == null || latestFeeding.getFeedingType() == null) {
            return FeedingType.PEITO_ESQUERDO;
        }
        if (latestFeeding.getFeedingType() == FeedingType.PEITO_ESQUERDO) {
            return FeedingType.PEITO_DIREITO;
        }
        return FeedingType.PEITO_ESQUERDO;
    }

    public static String formatLastBreastShort(BabyEvent latestFeeding) {
        if (latestFeeding == null || latestFeeding.getFeedingType() == null) return "—";
        switch (latestFeeding.getFeedingType()) {
            case PEITO_ESQUERDO: return "Esquerdo";
            case PEITO_DIREITO: return "Direito";
            case AMBOS_OS_PEITOS: return "Ambos";
            case FORMULA: return "Fórmula";
            case LEITE_MATERNO_MAMADEIRA: return "Mamadeira";
            default: return "—";
        }
    }

    public static FeedingCountdownState computeFeedingCountdown(
            BabyEvent latestFeeding,
            FamilySettings settings,
            long now
    ) {
        if (latestFeeding == null) {
            return new FeedingCountdownState(
                    false, 0L, null, null, 0L, false, false, 0f, "—", FeedingType.PEITO_ESQUERDO
            );
        }
        long intervalMs = settings.getFeedingIntervalMinutes() * 60_000L;
        long elapsedMs = Math.max(0L, now - latestFeeding.getTimestamp());
        long baseTargetMs = latestFeeding.getTimestamp() + intervalMs;

        Long snooze = settings.getSnoozeUntil();
        boolean hasActiveSnooze = snooze != null && snooze > baseTargetMs;
        long effectiveTargetMs = hasActiveSnooze ? snooze : baseTargetMs;

        long remainingMs = effectiveTargetMs - now;
        boolean isOverdue = remainingMs < 0L;
        long totalSpanMs = Math.max(1L, effectiveTargetMs - latestFeeding.getTimestamp());
        float progressRatio = Math.max(0f, Math.min(1f, (float) ((double) elapsedMs / (double) totalSpanMs)));

        return new FeedingCountdownState(
                true,
                elapsedMs,
                baseTargetMs,
                effectiveTargetMs,
                remainingMs,
                isOverdue,
                hasActiveSnooze,
                progressRatio,
                formatLastBreastShort(latestFeeding),
                getSuggestedNextBreast(latestFeeding)
        );
    }

    public static long computeSnoozeTarget(
            BabyEvent latestFeeding,
            FamilySettings settings,
            int addMinutes,
            long now
    ) {
        long intervalMs = settings.getFeedingIntervalMinutes() * 60_000L;
        long baseTarget = latestFeeding.getTimestamp() + intervalMs;
        Long snooze = settings.getSnoozeUntil();
        long anchor = (snooze != null && snooze > now) ? snooze : Math.max(baseTarget, now);
        return anchor + addMinutes * 60_000L;
    }

    public static Map<String, Long> computeChronologicalFeedingIntervals(List<BabyEvent> events) {
        List<BabyEvent> chronological = new ArrayList<>();
        for (BabyEvent ev : events) {
            if (!ev.isDeleted() && ev.getCategory() == EventCategory.FEEDING) {
                chronological.add(ev);
            }
        }
        chronological.sort(Comparator.comparingLong(BabyEvent::getTimestamp));
        Map<String, Long> result = new HashMap<>();
        for (int i = 1; i < chronological.size(); i++) {
            result.put(chronological.get(i).getId(),
                    chronological.get(i).getTimestamp() - chronological.get(i - 1).getTimestamp());
        }
        return result;
    }
}
