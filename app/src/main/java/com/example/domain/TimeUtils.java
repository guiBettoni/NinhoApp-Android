package com.example.domain;

import com.example.model.ParentRole;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public final class TimeUtils {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter HM_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", PT_BR);
    private static final DateTimeFormatter DATE_KEY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US);
    private static final DateTimeFormatter DATE_BR_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR);
    private static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ISO_INSTANT;

    private TimeUtils() {}

    public static String getDateKey(long timestamp) {
        LocalDateTime ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault());
        return ldt.format(DATE_KEY_FORMATTER);
    }

    public static String getTodayKey(long now) {
        return getDateKey(now);
    }

    public static String formatTimeHM(long timestamp) {
        LocalDateTime ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault());
        return ldt.format(HM_FORMATTER);
    }

    public static String formatDateBR(String dateKey) {
        try {
            LocalDate d = LocalDate.parse(dateKey, DATE_KEY_FORMATTER);
            return d.format(DATE_BR_FORMATTER);
        } catch (Exception e) {
            return dateKey;
        }
    }

    public static String formatCountdownHMS(long ms) {
        long absSeconds = Math.max(0L, Math.abs(ms) / 1000L);
        long hours = absSeconds / 3600L;
        long minutes = (absSeconds % 3600L) / 60L;
        long seconds = absSeconds % 60L;
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
    }

    public static String formatDurationHuman(long ms) {
        long totalMin = Math.max(0L, ms / 60_000L);
        long hours = totalMin / 60L;
        long minutes = totalMin % 60L;
        if (hours == 0L) return minutes + " min";
        if (minutes == 0L) return hours + "h";
        return String.format(Locale.US, "%dh %02dm", hours, minutes);
    }

    public static String formatRelativeAgo(Long timestamp, long now) {
        if (timestamp == null) return "Ainda hoje não";
        long diffMs = Math.max(0L, now - timestamp);
        long totalMin = diffMs / 60_000L;
        if (totalMin < 1L) return "agora mesmo";
        if (totalMin < 60L) return "há " + totalMin + " min";
        long h = totalMin / 60L;
        long m = totalMin % 60L;
        return m == 0L ? "há " + h + "h" : String.format(Locale.US, "há %dh%02d", h, m);
    }

    public static String formatIntervalLabel(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        if (h == 0) return m + "min";
        if (m == 0) return h + "h";
        return String.format(Locale.US, "%dh%02d", h, m);
    }

    public static long resolvePresetTimestamp(TimePreset preset, Long exactEpochMs, long now) {
        if (preset == TimePreset.EXACT) {
            return exactEpochMs != null ? exactEpochMs : now;
        }
        Integer ago = preset.getMinutesAgo();
        return now - (ago != null ? ago : 0) * 60_000L;
    }

    public static String getNurseryGreeting(ParentRole role, long now) {
        int hour = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault()).getHour();
        String parentTitle = role == ParentRole.PAI ? "papai" : "mamãe";
        if (hour <= 5) return "Boa madrugada, " + parentTitle;
        if (hour <= 11) return "Bom dia, " + parentTitle;
        if (hour <= 17) return "Boa tarde, " + parentTitle;
        return "Boa noite, " + parentTitle;
    }

    public static String formatBabyAgeLabel(String birthDate, long now) {
        if (birthDate == null || birthDate.trim().isEmpty()) return "Recém-nascida";
        try {
            LocalDate birth = LocalDate.parse(birthDate, DATE_KEY_FORMATTER);
            LocalDate today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate();
            long diffDays = ChronoUnit.DAYS.between(birth, today);
            if (diffDays < 0) return "Chegando logo";
            if (diffDays == 0) return "Recém-chegada";
            if (diffDays == 1) return "1 dia";
            if (diffDays < 60) return diffDays + " dias";
            long months = diffDays / 30L;
            return months == 1 ? "1 mês" : months + " meses";
        } catch (Exception e) {
            return "Recém-nascida";
        }
    }

    public static String toIsoString(long epochMs) {
        try {
            return ISO_FORMATTER.format(Instant.ofEpochMilli(epochMs));
        } catch (Exception e) {
            return ISO_FORMATTER.format(Instant.now());
        }
    }

    public static boolean isNightHour(long now) {
        int hour = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault()).getHour();
        return hour >= 19 || hour < 6;
    }
}
