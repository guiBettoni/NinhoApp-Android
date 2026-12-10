package com.example.ui;

import android.app.Application;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.NinhoApplication;
import com.example.data.NinhoRepository;
import com.example.domain.FeedingService;
import com.example.domain.MedicationService;
import com.example.domain.TimeUtils;
import com.example.model.AppTab;
import com.example.model.BabyCareConstants;
import com.example.model.BabyEvent;
import com.example.model.DiaperType;
import com.example.model.EventCategory;
import com.example.model.FamilyProfile;
import com.example.model.FamilySettings;
import com.example.model.FeedingType;
import com.example.model.MedicationConfig;
import com.example.model.MedicationFrequency;
import com.example.model.ParentRole;
import com.example.model.PumpSide;
import com.example.model.SyncState;
import com.example.model.ThemePreference;
import com.example.notifications.AudioChimePlayer;
import com.example.notifications.NurseryNotifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public class NinhoViewModel extends AndroidViewModel {
    public interface BooleanCallback {
        void onResult(boolean value);
    }

    public interface StringCallback {
        void onResult(String value);
    }

    public interface ImportCallback {
        void onComplete(Integer count, Throwable error);
    }

    private final NinhoRepository repo;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final MutableLiveData<AppTab> activeTab = new MutableLiveData<>(AppTab.HOJE);
    private final MutableLiveData<Boolean> showLanding = new MutableLiveData<>(false);
    private final MutableLiveData<Long> nowMs = new MutableLiveData<>(System.currentTimeMillis());
    private final MutableLiveData<ToastItem> toast = new MutableLiveData<>(null);
    private final MutableLiveData<Integer> affectionTick = new MutableLiveData<>(0);
    private final MutableLiveData<DiaperFeedback> lastDiaperFeedback = new MutableLiveData<>(null);
    private final MutableLiveData<String> backupStatusMessage = new MutableLiveData<>(null);

    private final MediatorLiveData<NinhoUiState> uiState = new MediatorLiveData<>();
    private final Set<String> firedAlertKeys = new HashSet<>();
    private List<BabyEvent> cachedSourceEvents;
    private String cachedTodayKey;
    private List<BabyEvent> cachedTodayEvents = Collections.emptyList();
    private BabyEvent cachedLatestFeeding;

    private Runnable toastClearRunnable = null;
    private Runnable diaperClearRunnable = null;

    private final Runnable clockTicker = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            nowMs.setValue(now);
            checkScheduledAlerts(now);
            mainHandler.postDelayed(this, BabyCareConstants.CLOCK_TICK_MS);
        }
    };

    public NinhoViewModel(@NonNull Application application) {
        super(application);
        this.repo = ((NinhoApplication) application).getRepository();

        uiState.addSource(repo.getProfile(), v -> rebuildUiState());
        uiState.addSource(repo.getEvents(), v -> rebuildUiState());
        uiState.addSource(repo.getSettings(), v -> rebuildUiState());
        uiState.addSource(repo.getSyncState(), v -> rebuildUiState());
        uiState.addSource(repo.getIsSyncingNow(), v -> rebuildUiState());
        uiState.addSource(repo.getLastSyncedAt(), v -> rebuildUiState());
        uiState.addSource(repo.getThemePreference(), v -> rebuildUiState());
        uiState.addSource(repo.getSoundMuted(), v -> rebuildUiState());
        uiState.addSource(repo.getNotificationsEnabled(), v -> rebuildUiState());
        uiState.addSource(activeTab, v -> rebuildUiState());
        uiState.addSource(showLanding, v -> rebuildUiState());
        uiState.addSource(nowMs, v -> rebuildUiState());
        uiState.addSource(toast, v -> rebuildUiState());
        uiState.addSource(affectionTick, v -> rebuildUiState());
        uiState.addSource(lastDiaperFeedback, v -> rebuildUiState());
        uiState.addSource(backupStatusMessage, v -> rebuildUiState());

        rebuildUiState();

        if (NurseryNotifier.hasNotificationPermission(application)) {
            repo.setNotificationsEnabled(true);
        }

        repo.setRemoteEventCallback(ev -> mainHandler.post(() -> {
            String label;
            switch (ev.getCategory()) {
                case FEEDING: label = "Mamada"; break;
                case SLEEP: label = "Soninho"; break;
                case PUMPING: label = "Extração"; break;
                case MEDICATION: label = ev.getMedName() != null ? ev.getMedName() : "Remédio"; break;
                case DIAPER: label = ev.getDiaperType() != null ? ev.getDiaperType().getWireName() : "Fralda"; break;
                default: label = "Registro"; break;
            }
            showToast(ev.getCreatedBy().getLabel() + " registrou " + label, ToastTone.SYNC, null, 3_500L);
        }));

        mainHandler.postDelayed(clockTicker, BabyCareConstants.CLOCK_TICK_MS);
    }

    @Override
    protected void onCleared() {
        mainHandler.removeCallbacks(clockTicker);
        if (toastClearRunnable != null) mainHandler.removeCallbacks(toastClearRunnable);
        if (diaperClearRunnable != null) mainHandler.removeCallbacks(diaperClearRunnable);
        repo.setRemoteEventCallback(null);
        super.onCleared();
    }

    public LiveData<NinhoUiState> getUiState() {
        return uiState;
    }

    private void rebuildUiState() {
        FamilyProfile profile = repo.getProfile().getValue();
        List<BabyEvent> events = repo.getEvents().getValue();
        if (events == null) events = Collections.emptyList();
        FamilySettings settings = repo.getSettings().getValue();
        if (settings == null) settings = FamilySettings.defaults();
        SyncState syncState = repo.getSyncState().getValue();
        if (syncState == null) syncState = SyncState.LOCAL_ONLY;
        boolean isSyncing = Boolean.TRUE.equals(repo.getIsSyncingNow().getValue());
        Long lastSynced = repo.getLastSyncedAt().getValue();
        ThemePreference themePref = repo.getThemePreference().getValue();
        if (themePref == null) themePref = ThemePreference.LIGHT;
        boolean muted = Boolean.TRUE.equals(repo.getSoundMuted().getValue());
        boolean notifEnabled = Boolean.TRUE.equals(repo.getNotificationsEnabled().getValue());
        AppTab tab = activeTab.getValue();
        if (tab == null) tab = AppTab.HOJE;
        boolean landing = Boolean.TRUE.equals(showLanding.getValue());
        long now = nowMs.getValue() != null ? nowMs.getValue() : System.currentTimeMillis();
        ToastItem toastItem = toast.getValue();
        int tick = affectionTick.getValue() != null ? affectionTick.getValue() : 0;
        DiaperFeedback diaperFb = lastDiaperFeedback.getValue();
        String backupMsg = backupStatusMessage.getValue();

        String todayKey = TimeUtils.getTodayKey(now);
        if (events != cachedSourceEvents || !todayKey.equals(cachedTodayKey)) {
            List<BabyEvent> today = new ArrayList<>();
            BabyEvent latest = null;
            for (BabyEvent ev : events) {
                if (TimeUtils.getDateKey(ev.getTimestamp()).equals(todayKey)) today.add(ev);
                if (latest == null && ev.getCategory() == EventCategory.FEEDING) latest = ev;
            }
            cachedSourceEvents = events;
            cachedTodayKey = todayKey;
            cachedTodayEvents = Collections.unmodifiableList(today);
            cachedLatestFeeding = latest;
        }
        FeedingType suggested = FeedingService.getSuggestedNextBreast(cachedLatestFeeding);
        boolean isDark;
        switch (themePref) {
            case DARK: isDark = true; break;
            case LIGHT: isDark = false; break;
            case AUTO:
            default: isDark = TimeUtils.isNightHour(now); break;
        }

        uiState.setValue(new NinhoUiState(
                profile, events, cachedTodayEvents, cachedLatestFeeding, suggested, settings,
                syncState, isSyncing, lastSynced, themePref, isDark, muted, notifEnabled,
                tab, landing, now, toastItem, tick, diaperFb, backupMsg
        ));
    }

    private void checkScheduledAlerts(long now) {
        NinhoUiState state = uiState.getValue();
        if (state == null || state.profile == null) return;
        String babyName = state.profile.getBabyName().trim().isEmpty()
                ? BabyCareConstants.APP_BABY_DEFAULT_NAME
                : state.profile.getBabyName();

        if (state.latestFeeding != null) {
            long intervalMs = state.settings.getFeedingIntervalMinutes() * 60_000L;
            long baseTarget = state.latestFeeding.getTimestamp() + intervalMs;
            Long snooze = state.settings.getSnoozeUntil();
            long targetMs = (snooze != null && snooze > baseTarget) ? snooze : baseTarget;
            if (now >= targetMs && (now - targetMs) < BabyCareConstants.ALERT_FIRE_WINDOW_MS) {
                String key = "feeding_" + state.latestFeeding.getId() + "_" + targetMs;
                if (firedAlertKeys.add(key)) {
                    showToast("Hora da mamada de " + babyName, ToastTone.INFO, null, 8_000L);
                    if (state.notificationsEnabled || !state.soundMuted) {
                        NurseryNotifier.sendBabyNotification(
                                getApplication(),
                                "Hora da próxima mamada",
                                "Intervalo concluído para " + babyName + ".",
                                state.soundMuted
                        );
                    }
                }
            }
        }

        if (!state.notificationsEnabled && state.soundMuted) return;

        String todayKey = TimeUtils.getTodayKey(now);
        for (MedicationConfig med : MedicationService.getActiveMedications(state.settings)) {
            if (med.getFrequency() == MedicationFrequency.ONCE || med.getFrequency() == MedicationFrequency.SOS) {
                continue;
            }
            int total = 3;
            try {
                total = Integer.parseInt(med.getFrequency().getWireName().replace("x", ""));
            } catch (NumberFormatException ignored) {
            }
            List<BabyEvent> doses = new ArrayList<>();
            for (BabyEvent ev : state.todayEvents) {
                if (MedicationService.doesEventMatchMedication(ev, med)) doses.add(ev);
            }
            doses.sort(Comparator.comparingLong(BabyEvent::getTimestamp));
            if (!doses.isEmpty() && doses.size() < total) {
                BabyEvent lastDose = doses.get(doses.size() - 1);
                int nextNum = doses.size() + 1;
                int hours = med.getIntervalHours() > 0 ? med.getIntervalHours() : 8;
                long target = lastDose.getTimestamp() + hours * 3_600_000L;
                if (now >= target && (now - target) < BabyCareConstants.ALERT_FIRE_WINDOW_MS) {
                    String key = "med_" + med.getId() + "_" + todayKey + "_" + nextNum + "_" + target;
                    if (firedAlertKeys.add(key)) {
                        NurseryNotifier.sendBabyNotification(
                                getApplication(),
                                "Hora do " + med.getName() + " (Dose " + nextNum + ")",
                                med.getDosage() + " · intervalo de " + med.getIntervalHours() + "h concluído.",
                                state.soundMuted
                        );
                    }
                }
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void triggerGentleHaptic() {
        try {
            Application ctx = getApplication();
            Vibrator vibrator;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = ctx.getSystemService(VibratorManager.class);
                vibrator = vm != null ? vm.getDefaultVibrator() : null;
            } else {
                vibrator = (Vibrator) ctx.getSystemService(Application.VIBRATOR_SERVICE);
            }
            if (vibrator != null) {
                vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) {
        }
    }

    private void celebrateCareMoment() {
        int cur = affectionTick.getValue() != null ? affectionTick.getValue() : 0;
        affectionTick.setValue(cur + 1);
        triggerGentleHaptic();
    }

    public void showToast(String message, ToastTone tone, Runnable onUndo, long durationMs) {
        if (toastClearRunnable != null) mainHandler.removeCallbacks(toastClearRunnable);
        toast.setValue(new ToastItem(
                System.currentTimeMillis() + "_" + Math.random(),
                message,
                tone,
                onUndo
        ));
        toastClearRunnable = () -> toast.setValue(null);
        mainHandler.postDelayed(toastClearRunnable, durationMs);
    }

    public void dismissToast() {
        if (toastClearRunnable != null) mainHandler.removeCallbacks(toastClearRunnable);
        toast.setValue(null);
    }

    public void setActiveTab(AppTab tab) {
        activeTab.setValue(tab);
    }

    public void setShowLanding(boolean show) {
        showLanding.setValue(show);
    }

    public void setThemePreference(ThemePreference pref) {
        repo.setThemePreference(pref);
    }

    public void cycleThemePreference() {
        NinhoUiState state = uiState.getValue();
        ThemePreference current = state != null ? state.themePreference : ThemePreference.LIGHT;
        ThemePreference next;
        switch (current) {
            case LIGHT: next = ThemePreference.DARK; break;
            case DARK: next = ThemePreference.AUTO; break;
            default: next = ThemePreference.LIGHT; break;
        }
        setThemePreference(next);
    }

    public void toggleMute() {
        NinhoUiState state = uiState.getValue();
        boolean next = state == null || !state.soundMuted;
        repo.setSoundMuted(next);
        if (!next) AudioChimePlayer.playGentleChime(false);
    }

    public void onNotificationPermissionResult(boolean granted) {
        repo.setNotificationsEnabled(granted);
        NinhoUiState state = uiState.getValue();
        AudioChimePlayer.playGentleChime(state != null && state.soundMuted);
        if (!granted) {
            showToast("Permissão bloqueada nas configurações do aparelho", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
            return;
        }
        NurseryNotifier.sendBabyNotification(
                getApplication(),
                "Avisos de mamada ativos",
                "Você receberá um lembrete carinhoso na hora da próxima mamada.",
                true
        );
        showToast("Avisos de mamada ativados", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void sendTestNotification() {
        NinhoUiState state = uiState.getValue();
        String baby = (state != null && state.profile != null)
                ? state.profile.getBabyName()
                : BabyCareConstants.APP_BABY_DEFAULT_NAME;
        NurseryNotifier.sendBabyNotification(
                getApplication(),
                "Hora da próxima mamada",
                "Lembrete de teste para " + baby + ".",
                state != null && state.soundMuted
        );
        showToast("Aviso de teste enviado", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void completeProfile(FamilyProfile profile, AppTab targetTab) {
        completeProfile(profile, targetTab, null);
    }

    public void completeProfile(FamilyProfile profile, AppTab targetTab, Integer initialIntervalMinutes) {
        repo.saveProfile(profile, initialIntervalMinutes);
        showLanding.setValue(false);
        if (targetTab != null) activeTab.setValue(targetTab);
    }

    public void forceSyncNow(BooleanCallback callback) {
        repo.getNetworkExecutor().execute(() -> {
            boolean ok = repo.forceSyncNowBlocking();
            mainHandler.post(() -> {
                if (callback != null) callback.onResult(ok);
            });
        });
    }

    public void updateFeedingInterval(int minutes) {
        repo.updateSettings(s -> s.toBuilder().feedingIntervalMinutes(minutes).build());
        showToast("Intervalo atualizado", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void snoozeFeeding(int minutes) {
        NinhoUiState state = uiState.getValue();
        if (state == null || state.latestFeeding == null) return;
        long nextTarget = FeedingService.computeSnoozeTarget(
                state.latestFeeding, state.settings, minutes, System.currentTimeMillis()
        );
        repo.updateSettings(s -> s.toBuilder().snoozeUntil(nextTarget).build());
        showToast("Adiada por +" + minutes + " min", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void cancelSnooze() {
        repo.updateSettings(s -> s.toBuilder().snoozeUntil(null).build());
        showToast("Adiamento cancelado", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void addFeeding(long timestamp, FeedingType feedingType, Integer durationMinutes, Integer volumeMl) {
        repo.getIoExecutor().execute(() -> {
            BabyEvent created = repo.addEventBlocking(
                    EventCategory.FEEDING, timestamp, null, feedingType,
                    durationMinutes, volumeMl, null, null, null, null, null, null, null
            );
            if (created == null) return;
            mainHandler.post(() -> {
                celebrateCareMoment();
                showToast("Mamada salva com carinho", ToastTone.SUCCESS,
                        () -> deleteEventById(created.getId()), BabyCareConstants.UNDO_WINDOW_MS);
            });
        });
    }

    public void addOccurrence(String title, String tag, String note, String photo, boolean showToPediatrician) {
        repo.getIoExecutor().execute(() -> {
            long now = System.currentTimeMillis();
            JSONArray updates = new JSONArray();
            JSONObject first = new JSONObject();
            try {
                first.put("id", "upd_" + now);
                first.put("timestamp", now);
                first.put("note", note == null ? "" : note);
                if (photo != null) first.put("photo", photo);
                updates.put(first);
            } catch (Exception ignored) { }
            BabyEvent created = repo.addOccurrenceBlocking(title, tag, note, null, showToPediatrician, updates.toString());
            if (created != null) mainHandler.post(() -> showToast("Ocorrência salva", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS));
        });
    }

    public void appendOccurrenceUpdate(BabyEvent event, String note, String photo) {
        try {
            JSONArray updates = event.getOccurrenceUpdatesJson() != null
                    ? new JSONArray(event.getOccurrenceUpdatesJson()) : new JSONArray();
            long now = System.currentTimeMillis();
            JSONObject update = new JSONObject();
            update.put("id", "upd_" + now);
            update.put("timestamp", now);
            update.put("note", note == null ? "" : note);
            if (photo != null) update.put("photo", photo);
            updates.put(update);
            repo.updateEvent(event.getId(), current -> current.toBuilder()
                    .occurrenceUpdatesJson(updates.toString()).build());
            showToast("Atualização adicionada", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS);
        } catch (Exception ignored) {
            showToast("Não foi possível salvar a atualização", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
        }
    }

    public void startLiveFeeding(FeedingType type) {
        NinhoUiState state = uiState.getValue();
        if (state == null || state.profile == null) return;
        ParentRole role = state.profile.getRole();
        repo.updateSettings(s -> s.toBuilder()
                .activeFeedingStart(System.currentTimeMillis())
                .activeFeedingType(type)
                .activeFeedingBy(role)
                .build());
        triggerGentleHaptic();
        showToast("Mamada iniciada: " + type.getWireName(), ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void stopLiveFeeding(boolean save, Integer volumeMl) {
        NinhoUiState state = uiState.getValue();
        if (state == null) return;
        FamilySettings s = state.settings;
        FamilyProfile prof = state.profile;
        repo.getIoExecutor().execute(() -> {
            if (save && s.getActiveFeedingStart() != null && s.getActiveFeedingType() != null) {
                int durationMin = Math.max(1, (int) Math.round((System.currentTimeMillis() - s.getActiveFeedingStart()) / 60_000.0));
                ParentRole actor = s.getActiveFeedingBy() != null ? s.getActiveFeedingBy() : (prof != null ? prof.getRole() : ParentRole.MAE);
                BabyEvent created = repo.addEventBlocking(
                        EventCategory.FEEDING, s.getActiveFeedingStart(), actor,
                        s.getActiveFeedingType(), durationMin, volumeMl,
                        null, null, null, null, null, null, null
                );
                if (created != null) {
                    mainHandler.post(() -> {
                        celebrateCareMoment();
                        showToast("Mamada salva com carinho (" + durationMin + " min)", ToastTone.SUCCESS,
                                () -> deleteEventById(created.getId()), BabyCareConstants.UNDO_WINDOW_MS);
                    });
                }
            }
            repo.updateSettings(curr -> curr.toBuilder()
                    .activeFeedingStart(null)
                    .activeFeedingType(null)
                    .activeFeedingBy(null)
                    .build());
        });
    }

    public void toggleSleep() {
        NinhoUiState state = uiState.getValue();
        if (state == null || state.profile == null) return;
        FamilySettings s = state.settings;
        ParentRole role = state.profile.getRole();
        if (s.getActiveSleepStart() == null) {
            repo.updateSettings(curr -> curr.toBuilder()
                    .activeSleepStart(System.currentTimeMillis())
                    .activeSleepBy(role)
                    .build());
            triggerGentleHaptic();
            showToast("Soninho iniciado", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
        } else {
            long start = s.getActiveSleepStart();
            int durationMin = Math.max(1, (int) Math.round((System.currentTimeMillis() - start) / 60_000.0));
            ParentRole actor = s.getActiveSleepBy() != null ? s.getActiveSleepBy() : role;
            repo.getIoExecutor().execute(() -> {
                BabyEvent created = repo.addEventBlocking(
                        EventCategory.SLEEP, start, actor, null, durationMin,
                        null, null, null, null, null, null, null, null
                );
                repo.updateSettings(curr -> curr.toBuilder()
                        .activeSleepStart(null)
                        .activeSleepBy(null)
                        .build());
                if (created != null) {
                    mainHandler.post(() -> {
                        celebrateCareMoment();
                        showToast("Soninho salvo (" + durationMin + " min)", ToastTone.SUCCESS,
                                () -> deleteEventById(created.getId()), BabyCareConstants.UNDO_WINDOW_MS);
                    });
                }
            });
        }
    }

    public void addPumping(long timestamp, PumpSide side, int volumeMl) {
        repo.getIoExecutor().execute(() -> {
            BabyEvent created = repo.addEventBlocking(
                    EventCategory.PUMPING, timestamp, null, null, null, volumeMl,
                    side, null, null, null, null, null, null
            );
            if (created == null) return;
            mainHandler.post(() -> {
                celebrateCareMoment();
                showToast("Extração salva (" + volumeMl + " mL)", ToastTone.SUCCESS,
                        () -> deleteEventById(created.getId()), BabyCareConstants.UNDO_WINDOW_MS);
            });
        });
    }

    public void quickDiaper(DiaperType type) {
        repo.getIoExecutor().execute(() -> {
            BabyEvent created = repo.addEventBlocking(
                    EventCategory.DIAPER, System.currentTimeMillis(), null, null, null,
                    null, null, type, null, null, null, null, null
            );
            if (created == null) return;
            mainHandler.post(() -> {
                if (diaperClearRunnable != null) mainHandler.removeCallbacks(diaperClearRunnable);
                long expiresAt = System.currentTimeMillis() + BabyCareConstants.UNDO_WINDOW_MS;
                lastDiaperFeedback.setValue(new DiaperFeedback(created.getId(), type, expiresAt));
                diaperClearRunnable = () -> lastDiaperFeedback.setValue(null);
                mainHandler.postDelayed(diaperClearRunnable, BabyCareConstants.UNDO_WINDOW_MS);

                celebrateCareMoment();
                showToast(type.getWireName() + " salvo com carinho", ToastTone.SUCCESS,
                        () -> undoDiaper(created.getId()), BabyCareConstants.UNDO_WINDOW_MS);
            });
        });
    }

    public void undoDiaper(String id) {
        if (diaperClearRunnable != null) mainHandler.removeCallbacks(diaperClearRunnable);
        lastDiaperFeedback.setValue(null);
        repo.deleteEvent(id);
        showToast("Registro desfeito", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void giveMedication(MedicationConfig med, int doseNumber) {
        NinhoUiState state = uiState.getValue();
        if (state == null) return;
        List<BabyEvent> dosesToday = new ArrayList<>();
        for (BabyEvent ev : state.todayEvents) {
            if (MedicationService.doesEventMatchMedication(ev, med)) dosesToday.add(ev);
        }
        if (med.getFrequency() == MedicationFrequency.ONCE && !dosesToday.isEmpty()) return;
        if (med.getFrequency() != MedicationFrequency.SOS) {
            for (BabyEvent ev : dosesToday) {
                if (ev.getMedDoseNumber() != null && ev.getMedDoseNumber() == doseNumber) return;
            }
        }
        repo.getIoExecutor().execute(() -> {
            BabyEvent created = repo.addEventBlocking(
                    EventCategory.MEDICATION, System.currentTimeMillis(), null, null, null, null,
                    null, null, med.getId(), med.getName(), med.getDosage(), doseNumber, null
            );
            if (created == null) return;
            mainHandler.post(() -> {
                celebrateCareMoment();
                String msg = med.getFrequency() == MedicationFrequency.ONCE
                        ? med.getName() + " registrado com carinho"
                        : med.getName() + " Dose " + doseNumber + " salva";
                showToast(msg, ToastTone.SUCCESS, () -> deleteEventById(created.getId()), BabyCareConstants.UNDO_WINDOW_MS);
            });
        });
    }

    public void addMedicationConfig(String name, String dosage, MedicationFrequency frequency, int intervalHours) {
        repo.addMedicationConfig(name, dosage, frequency, intervalHours);
        celebrateCareMoment();
        showToast(name + " adicionado", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void updateMedicationConfig(String id, String name, String dosage, MedicationFrequency frequency, int intervalHours) {
        repo.updateMedicationConfig(id, name, dosage, frequency, intervalHours);
        showToast("Medicamento atualizado", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void deleteMedicationConfig(String id) {
        repo.deleteMedicationConfig(id);
        showToast("Medicamento removido", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void updateEvent(String id, NinhoRepository.EventTransformer transformer) {
        repo.updateEvent(id, transformer);
        showToast("Registro atualizado", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void deleteEventById(String id) {
        repo.deleteEvent(id);
        showToast("Registro excluído", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }

    public void exportBackupJson(StringCallback callback) {
        repo.getIoExecutor().execute(() -> {
            String json = repo.exportBackupJsonBlocking();
            mainHandler.post(() -> callback.onResult(json));
        });
    }

    public void importBackupJson(String rawJson, ImportCallback callback) {
        repo.getIoExecutor().execute(() -> {
            try {
                int count = repo.importBackupJsonBlocking(rawJson);
                mainHandler.post(() -> {
                    showToast("Backup restaurado", ToastTone.SUCCESS, null, BabyCareConstants.TOAST_DEFAULT_MS);
                    callback.onComplete(count, null);
                });
            } catch (Throwable t) {
                mainHandler.post(() -> callback.onComplete(null, t));
            }
        });
    }

    public void setBackupStatusMessage(String message) {
        backupStatusMessage.setValue(message);
    }

    public void resetAllData() {
        repo.resetAllData();
        backupStatusMessage.setValue(null);
        showToast("Dados zerados", ToastTone.INFO, null, BabyCareConstants.TOAST_DEFAULT_MS);
    }
}
