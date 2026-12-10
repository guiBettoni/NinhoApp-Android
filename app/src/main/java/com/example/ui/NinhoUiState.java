package com.example.ui;

import com.example.model.AppTab;
import com.example.model.BabyEvent;
import com.example.model.FamilyProfile;
import com.example.model.FamilySettings;
import com.example.model.FeedingType;
import com.example.model.SyncState;
import com.example.model.ThemePreference;

import java.util.List;

public final class NinhoUiState {
    public final FamilyProfile profile;
    public final List<BabyEvent> events;
    public final List<BabyEvent> todayEvents;
    public final BabyEvent latestFeeding;
    public final FeedingType suggestedBreast;
    public final FamilySettings settings;
    public final SyncState syncState;
    public final boolean isSyncingNow;
    public final Long lastSyncedAt;
    public final ThemePreference themePreference;
    public final boolean isDark;
    public final boolean soundMuted;
    public final boolean notificationsEnabled;
    public final AppTab activeTab;
    public final boolean showLanding;
    public final long nowMs;
    public final ToastItem toast;
    public final int affectionTick;
    public final DiaperFeedback lastDiaperFeedback;
    public final String backupStatusMessage;

    public NinhoUiState(
            FamilyProfile profile,
            List<BabyEvent> events,
            List<BabyEvent> todayEvents,
            BabyEvent latestFeeding,
            FeedingType suggestedBreast,
            FamilySettings settings,
            SyncState syncState,
            boolean isSyncingNow,
            Long lastSyncedAt,
            ThemePreference themePreference,
            boolean isDark,
            boolean soundMuted,
            boolean notificationsEnabled,
            AppTab activeTab,
            boolean showLanding,
            long nowMs,
            ToastItem toast,
            int affectionTick,
            DiaperFeedback lastDiaperFeedback,
            String backupStatusMessage
    ) {
        this.profile = profile;
        this.events = events;
        this.todayEvents = todayEvents;
        this.latestFeeding = latestFeeding;
        this.suggestedBreast = suggestedBreast;
        this.settings = settings;
        this.syncState = syncState;
        this.isSyncingNow = isSyncingNow;
        this.lastSyncedAt = lastSyncedAt;
        this.themePreference = themePreference;
        this.isDark = isDark;
        this.soundMuted = soundMuted;
        this.notificationsEnabled = notificationsEnabled;
        this.activeTab = activeTab;
        this.showLanding = showLanding;
        this.nowMs = nowMs;
        this.toast = toast;
        this.affectionTick = affectionTick;
        this.lastDiaperFeedback = lastDiaperFeedback;
        this.backupStatusMessage = backupStatusMessage;
    }
}
