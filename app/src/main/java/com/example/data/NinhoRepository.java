package com.example.data;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.data.local.BabyEventDao;
import com.example.data.local.BabyEventEntity;
import com.example.data.local.PreferencesStore;
import com.example.data.sync.CloudRelayClient;
import com.example.domain.TimeUtils;
import com.example.domain.Validators;
import com.example.model.BabyCareConstants;
import com.example.model.BabyEvent;
import com.example.model.BackupPayload;
import com.example.model.DiaperType;
import com.example.model.EventCategory;
import com.example.model.FamilyProfile;
import com.example.model.FamilySettings;
import com.example.model.FeedingType;
import com.example.model.JsonCodec;
import com.example.model.MedicationConfig;
import com.example.model.MedicationFrequency;
import com.example.model.ParentRole;
import com.example.model.PumpSide;
import com.example.model.RelayEnvelope;
import com.example.model.SyncState;
import com.example.model.ThemePreference;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class NinhoRepository {
    public interface SettingsTransformer {
        FamilySettings apply(FamilySettings current);
    }

    public interface EventTransformer {
        BabyEvent apply(BabyEvent current);
    }

    public interface RemoteEventCallback {
        void onRemoteEvent(BabyEvent event);
    }

    private final Context context;
    private final BabyEventDao eventDao;
    private final PreferencesStore prefsStore;
    private final CloudRelayClient relayClient;

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService networkExecutor = Executors.newSingleThreadExecutor();
    private final ScheduledExecutorService syncScheduler = Executors.newSingleThreadScheduledExecutor();

    private String deviceId = "";
    private volatile String activeFamilyCode = null;
    private volatile String currentTopic = null;
    private volatile CloudRelayClient.CloseableHandle closeSse = null;
    private ScheduledFuture<?> reconnectFuture = null;
    private volatile RemoteEventCallback remoteEventCallback = null;

    private final MutableLiveData<Boolean> relayConnected = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isSyncingNow = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> hadPriorConnection = new MutableLiveData<>(false);
    private final MutableLiveData<Long> lastSyncedAt = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> isNetworkAvailable = new MutableLiveData<>(false);

    private final LiveData<List<BabyEvent>> eventsLiveData;
    private final MediatorLiveData<SyncState> syncStateLiveData = new MediatorLiveData<>(SyncState.LOCAL_ONLY);

    public NinhoRepository(
            Context context,
            BabyEventDao eventDao,
            PreferencesStore prefsStore,
            CloudRelayClient relayClient
    ) {
        this.context = context.getApplicationContext();
        this.eventDao = eventDao;
        this.prefsStore = prefsStore;
        this.relayClient = relayClient;
        this.isNetworkAvailable.setValue(checkNetworkOnline());

        LiveData<List<BabyEvent>> emptyEvents = new MutableLiveData<>(Collections.emptyList());
        this.eventsLiveData = Transformations.switchMap(prefsStore.getProfile(), prof -> {
            if (prof == null) return emptyEvents;
            return Transformations.map(eventDao.observeAllForFamily(prof.getFamilyCode()), entities -> {
                List<BabyEvent> list = new ArrayList<>();
                if (entities != null) {
                    for (BabyEventEntity entity : entities) {
                        BabyEvent domain = entity.toDomain();
                        if (domain != null && !domain.isDeleted()) list.add(domain);
                    }
                }
                list.sort((a, b) -> {
                    int cmp = Long.compare(b.getTimestamp(), a.getTimestamp());
                    return cmp != 0 ? cmp : Long.compare(b.getUpdatedAt(), a.getUpdatedAt());
                });
                return list;
            });
        });

        syncStateLiveData.addSource(isNetworkAvailable, v -> recomputeSyncState());
        syncStateLiveData.addSource(relayConnected, v -> recomputeSyncState());
        syncStateLiveData.addSource(isSyncingNow, v -> recomputeSyncState());
        syncStateLiveData.addSource(hadPriorConnection, v -> recomputeSyncState());

        ioExecutor.execute(() -> deviceId = prefsStore.getOrCreateDeviceId());
        prefsStore.getProfile().observeForever(this::restartSyncForProfile);
        registerNetworkCallback();
    }

    public LiveData<FamilyProfile> getProfile() { return prefsStore.getProfile(); }
    public LiveData<List<BabyEvent>> getEvents() { return eventsLiveData; }
    public LiveData<FamilySettings> getSettings() { return prefsStore.getSettings(); }
    public LiveData<SyncState> getSyncState() { return syncStateLiveData; }
    public LiveData<Boolean> getIsSyncingNow() { return isSyncingNow; }
    public LiveData<Long> getLastSyncedAt() { return lastSyncedAt; }
    public LiveData<ThemePreference> getThemePreference() { return prefsStore.getThemePreference(); }
    public LiveData<Boolean> getSoundMuted() { return prefsStore.getSoundMuted(); }
    public LiveData<Boolean> getNotificationsEnabled() { return prefsStore.getNotificationsEnabled(); }

    public void setRemoteEventCallback(RemoteEventCallback callback) {
        this.remoteEventCallback = callback;
    }

    private void recomputeSyncState() {
        boolean online = Boolean.TRUE.equals(isNetworkAvailable.getValue());
        boolean connected = Boolean.TRUE.equals(relayConnected.getValue());
        boolean syncing = Boolean.TRUE.equals(isSyncingNow.getValue());
        boolean hadPrior = Boolean.TRUE.equals(hadPriorConnection.getValue());
        SyncState next;
        if (!online) next = SyncState.LOCAL_ONLY;
        else if (connected) next = SyncState.CONNECTED;
        else if (syncing) next = SyncState.SYNCING;
        else if (hadPrior) next = SyncState.RECONNECTING;
        else next = SyncState.LOCAL_ONLY;
        syncStateLiveData.postValue(next);
    }

    private boolean checkNetworkOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            Network net = cm.getActiveNetwork();
            if (net == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return true;
        }
    }

    private void registerNetworkCallback() {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    isNetworkAvailable.postValue(true);
                    networkExecutor.execute(() -> {
                        FamilyProfile prof = prefsStore.getProfileSync();
                        if (prof != null) {
                            String topic = currentTopic != null ? currentTopic : relayClient.deriveFamilyTopic(prof.getFamilyCode());
                            pollAndMerge(topic, prof.getFamilyCode(), true);
                        }
                    });
                }

                @Override
                public void onLost(@NonNull Network network) {
                    boolean online = checkNetworkOnline();
                    isNetworkAvailable.postValue(online);
                    if (!online) relayConnected.postValue(false);
                }
            });
        } catch (Exception ignored) {
        }
    }

    private synchronized void restartSyncForProfile(FamilyProfile prof) {
        String nextFamilyCode = prof != null ? prof.getFamilyCode() : null;
        if (java.util.Objects.equals(activeFamilyCode, nextFamilyCode)) {
            return;
        }
        activeFamilyCode = nextFamilyCode;

        if (reconnectFuture != null) {
            reconnectFuture.cancel(true);
            reconnectFuture = null;
        }
        if (closeSse != null) {
            closeSse.close();
            closeSse = null;
        }
        relayConnected.postValue(false);

        if (prof == null) {
            currentTopic = null;
            hadPriorConnection.postValue(false);
            return;
        }

        final String familyCode = prof.getFamilyCode();
        final String topic = relayClient.deriveFamilyTopic(familyCode);
        currentTopic = topic;

        networkExecutor.execute(() -> {
            isSyncingNow.postValue(true);
            pollAndMerge(topic, familyCode, false);
            isSyncingNow.postValue(false);
            connectSseStream(topic, familyCode);
        });
    }

    private void connectSseStream(String topic, String familyCode) {
        if (!topic.equals(currentTopic)) return;
        if (closeSse != null) {
            closeSse.close();
            closeSse = null;
        }
        closeSse = relayClient.openSseStream(topic, new CloudRelayClient.SseListener() {
            @Override
            public void onOpen() {
                relayConnected.postValue(true);
                hadPriorConnection.postValue(true);
                isSyncingNow.postValue(false);
                lastSyncedAt.postValue(System.currentTimeMillis());
            }

            @Override
            public void onMessage(String rawMessage) {
                ioExecutor.execute(() -> handleRawMessage(rawMessage, familyCode, true));
            }

            @Override
            public void onError() {
                relayConnected.postValue(false);
                if (!topic.equals(currentTopic)) return;
                if (reconnectFuture != null) reconnectFuture.cancel(false);
                reconnectFuture = syncScheduler.schedule(() -> networkExecutor.execute(() -> {
                    if (!topic.equals(currentTopic)) return;
                    pollAndMerge(topic, familyCode, true);
                    connectSseStream(topic, familyCode);
                }), 10, TimeUnit.SECONDS);
            }
        });
    }

    private boolean pollAndMerge(String topic, String familyCode, boolean notifyIfNew) {
        CloudRelayClient.PollResult result = relayClient.pollRelayMessages(topic, BabyCareConstants.RELAY_POLL_SINCE);
        if (!result.success) {
            relayConnected.postValue(false);
            return false;
        }
        if (!result.messages.isEmpty()) {
            final List<String> msgs = new ArrayList<>(result.messages);
            try {
                ioExecutor.submit(() -> {
                    for (String raw : msgs) {
                        handleRawMessage(raw, familyCode, notifyIfNew);
                    }
                }).get(15, TimeUnit.SECONDS);
            } catch (Exception e) {
                relayConnected.postValue(false);
                return false;
            }
        }
        relayConnected.postValue(true);
        hadPriorConnection.postValue(true);
        lastSyncedAt.postValue(System.currentTimeMillis());
        return true;
    }

    private void handleRawMessage(String raw, String familyCode, boolean notifyIfNew) {
        RelayEnvelope env = relayClient.decryptEnvelope(familyCode, raw);
        if (env == null) return;
        String myId = getDeviceIdSync();
        if (myId.equals(env.getSenderId())) return;

        switch (env.getKind()) {
            case "event":
                if (env.getEvent() != null) applyIncomingEvent(familyCode, env.getEvent(), notifyIfNew);
                break;
            case "settings":
                if (env.getSettings() != null) applyIncomingSettings(familyCode, env.getSettings());
                break;
            case "snapshot":
                for (BabyEvent ev : env.getEvents()) {
                    applyIncomingEvent(familyCode, ev, false);
                }
                if (env.getSettings() != null) applyIncomingSettings(familyCode, env.getSettings());
                break;
            case "reset": {
                // Ignore legacy bulk-reset envelopes. They can erase records that were not
                // downloaded on this device. Newer clients synchronize individual tombstones.
                break;
            }
        }
        lastSyncedAt.postValue(System.currentTimeMillis());
    }

    private void applyIncomingEvent(String familyCode, BabyEvent incomingRaw, boolean notifyIfNew) {
        BabyEvent parsed = Validators.sanitizeEvent(incomingRaw);
        if (parsed == null) return;
        BabyEventEntity existingEntity = eventDao.getById(parsed.getId(), familyCode);
        BabyEvent existing = existingEntity != null ? existingEntity.toDomain() : null;
        if (existing != null && !Validators.shouldAcceptIncoming(
                existing.getUpdatedAt(), parsed.getUpdatedAt(),
                existing.getUpdatedAtIso(), parsed.getUpdatedAtIso())) {
            return;
        }
        eventDao.upsert(BabyEventEntity.fromDomain(familyCode, parsed));
        if (notifyIfNew && existing == null && !parsed.isDeleted()
                && (System.currentTimeMillis() - parsed.getUpdatedAt()) < BabyCareConstants.NEW_EVENT_WINDOW_MS) {
            RemoteEventCallback cb = remoteEventCallback;
            if (cb != null) cb.onRemoteEvent(parsed);
        }
    }

    private void applyIncomingSettings(String familyCode, FamilySettings incoming) {
        FamilySettings current = prefsStore.loadFamilySettings(familyCode);
        if (!Validators.shouldAcceptIncoming(
                current.getUpdatedAt(), incoming.getUpdatedAt(),
                current.getUpdatedAtIso(), incoming.getUpdatedAtIso())) {
            return;
        }
        prefsStore.saveFamilySettings(familyCode, Validators.normalizeSettings(incoming));
    }

    private void broadcastRelayAsync(String familyCode, RelayEnvelope envelope) {
        networkExecutor.execute(() -> broadcastRelay(familyCode, envelope));
    }

    private boolean broadcastRelay(String familyCode, RelayEnvelope envelope) {
        try {
            String topic = currentTopic != null ? currentTopic : relayClient.deriveFamilyTopic(familyCode);
            currentTopic = topic;
            String encrypted = relayClient.encryptEnvelope(familyCode, envelope);
            boolean ok = relayClient.publishRelayMessage(topic, encrypted);
            if (ok) {
                relayConnected.postValue(true);
                hadPriorConnection.postValue(true);
                lastSyncedAt.postValue(System.currentTimeMillis());
            }
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    private String getDeviceIdSync() {
        if (deviceId == null || deviceId.isEmpty()) {
            deviceId = prefsStore.getOrCreateDeviceId();
        }
        return deviceId;
    }

    public void saveProfile(FamilyProfile profile) {
        saveProfile(profile, null);
    }

    public void saveProfile(FamilyProfile profile, Integer initialIntervalMinutes) {
        ioExecutor.execute(() -> {
            prefsStore.saveProfile(profile);
            if (initialIntervalMinutes != null) {
                updateSettingsSync(s -> s.toBuilder().feedingIntervalMinutes(initialIntervalMinutes).build());
            }
        });
    }

    public void setThemePreference(ThemePreference pref) {
        prefsStore.setThemePreference(pref);
    }

    public void setSoundMuted(boolean muted) {
        prefsStore.setSoundMuted(muted);
    }

    public void setNotificationsEnabled(boolean enabled) {
        prefsStore.setNotificationsEnabled(enabled);
    }

    public boolean forceSyncNowBlocking() {
        FamilyProfile prof = prefsStore.getProfileSync();
        if (prof == null) return false;
        isSyncingNow.postValue(true);
        try {
            String topic = currentTopic != null ? currentTopic : relayClient.deriveFamilyTopic(prof.getFamilyCode());
            currentTopic = topic;
            pollAndMerge(topic, prof.getFamilyCode(), false);
            List<BabyEventEntity> entities = eventDao.getAllForFamily(prof.getFamilyCode());
            List<BabyEvent> allEvents = new ArrayList<>();
            for (BabyEventEntity entity : entities) {
                BabyEvent d = entity.toDomain();
                if (d != null) allEvents.add(d);
            }
            FamilySettings currentSettings = prefsStore.loadFamilySettings(prof.getFamilyCode());
            return broadcastRelay(prof.getFamilyCode(), new RelayEnvelope(
                    "snapshot", getDeviceIdSync(), null, currentSettings, allEvents
            ));
        } finally {
            isSyncingNow.postValue(false);
        }
    }

    public void updateSettings(SettingsTransformer transformer) {
        ioExecutor.execute(() -> updateSettingsSync(transformer));
    }

    private void updateSettingsSync(SettingsTransformer transformer) {
        FamilyProfile prof = prefsStore.getProfileSync();
        if (prof == null) return;
        FamilySettings prev = prefsStore.loadFamilySettings(prof.getFamilyCode());
        long nextTs = Math.max(System.currentTimeMillis(), prev.getUpdatedAt() + 1);
        FamilySettings updated = Validators.normalizeSettings(
                transformer.apply(prev).toBuilder()
                        .updatedAt(nextTs)
                        .updatedAtIso(TimeUtils.toIsoString(nextTs))
                        .build()
        );
        prefsStore.saveFamilySettings(prof.getFamilyCode(), updated);
        broadcastRelayAsync(prof.getFamilyCode(), new RelayEnvelope("settings", getDeviceIdSync(), null, updated, null));
    }

    public BabyEvent addEventBlocking(
            EventCategory category,
            long timestamp,
            ParentRole createdBy,
            FeedingType feedingType,
            Integer durationMinutes,
            Integer volumeMl,
            PumpSide pumpSide,
            DiaperType diaperType,
            String medId,
            String medName,
            String medDosage,
            Integer medDoseNumber,
            String note
    ) {
        FamilyProfile prof = prefsStore.getProfileSync();
        if (prof == null) return null;
        ParentRole actor = createdBy != null ? createdBy : prof.getRole();
        long now = System.currentTimeMillis();
        BabyEvent candidate = new BabyEvent.Builder()
                .id(Validators.createDeterministicId("ev", actor))
                .category(category)
                .timestamp(timestamp)
                .timestampIso(TimeUtils.toIsoString(timestamp))
                .createdBy(actor)
                .updatedAt(now)
                .updatedAtIso(TimeUtils.toIsoString(now))
                .deleted(false)
                .feedingType(feedingType)
                .durationMinutes(durationMinutes)
                .volumeMl(volumeMl)
                .pumpSide(pumpSide)
                .diaperType(diaperType)
                .medId(medId)
                .medName(medName)
                .medDosage(medDosage)
                .medDoseNumber(medDoseNumber)
                .note(note)
                .build();
        BabyEvent validated = Validators.sanitizeEvent(candidate);
        if (validated == null) return null;

        if (validated.getCategory() == EventCategory.FEEDING) {
            Long latestTsObj = eventDao.getLatestFeedingTimestamp(prof.getFamilyCode());
            long latestTs = latestTsObj != null ? latestTsObj : 0L;
            FamilySettings curSettings = prefsStore.loadFamilySettings(prof.getFamilyCode());
            if (validated.getTimestamp() >= latestTs && curSettings.getSnoozeUntil() != null) {
                updateSettingsSync(s -> s.toBuilder().snoozeUntil(null).build());
            }
        }

        eventDao.upsert(BabyEventEntity.fromDomain(prof.getFamilyCode(), validated));
        broadcastRelayAsync(
                prof.getFamilyCode(),
                new RelayEnvelope("event", getDeviceIdSync(), validated, null, null)
        );
        return validated;
    }

    public BabyEvent addOccurrenceBlocking(String title, String tag, String note,
            String photo, boolean showToPediatrician, String updatesJson) {
        FamilyProfile prof = prefsStore.getProfileSync();
        if (prof == null) return null;
        long now = System.currentTimeMillis();
        BabyEvent candidate = new BabyEvent.Builder()
                .id(Validators.createDeterministicId("ev", prof.getRole()))
                .category(EventCategory.OCCURRENCE)
                .timestamp(now).timestampIso(TimeUtils.toIsoString(now))
                .createdBy(prof.getRole()).updatedAt(now).updatedAtIso(TimeUtils.toIsoString(now))
                .occurrenceTitle(title).occurrenceTag(tag).note(note)
                .occurrencePhoto(photo).showToPediatrician(showToPediatrician)
                .occurrenceUpdatesJson(updatesJson).build();
        BabyEvent valid = Validators.sanitizeEvent(candidate);
        if (valid == null) return null;
        eventDao.upsert(BabyEventEntity.fromDomain(prof.getFamilyCode(), valid));
        broadcastRelayAsync(prof.getFamilyCode(), new RelayEnvelope("event", getDeviceIdSync(), valid, null, null));
        return valid;
    }

    public void updateEvent(String id, EventTransformer transformer) {
        ioExecutor.execute(() -> {
            FamilyProfile prof = prefsStore.getProfileSync();
            if (prof == null) return;
            BabyEventEntity entity = eventDao.getById(id, prof.getFamilyCode());
            BabyEvent existing = entity != null ? entity.toDomain() : null;
            if (existing == null) return;
            long nextTs = Math.max(System.currentTimeMillis(), existing.getUpdatedAt() + 1);
            BabyEvent patched = transformer.apply(existing);
            BabyEvent merged = Validators.sanitizeEvent(patched.toBuilder()
                    .id(id)
                    .timestampIso(TimeUtils.toIsoString(patched.getTimestamp()))
                    .updatedAt(nextTs)
                    .updatedAtIso(TimeUtils.toIsoString(nextTs))
                    .build());
            if (merged == null) return;
            eventDao.upsert(BabyEventEntity.fromDomain(prof.getFamilyCode(), merged));
            broadcastRelayAsync(prof.getFamilyCode(), new RelayEnvelope("event", getDeviceIdSync(), merged, null, null));
        });
    }

    public void deleteEvent(String id) {
        ioExecutor.execute(() -> {
            FamilyProfile prof = prefsStore.getProfileSync();
            if (prof == null) return;
            BabyEventEntity entity = eventDao.getById(id, prof.getFamilyCode());
            BabyEvent existing = entity != null ? entity.toDomain() : null;
            if (existing == null) return;
            long nextTs = Math.max(System.currentTimeMillis(), existing.getUpdatedAt() + 1);
            BabyEvent tombstone = existing.toBuilder()
                    .deleted(true)
                    .updatedAt(nextTs)
                    .updatedAtIso(TimeUtils.toIsoString(nextTs))
                    .build();
            eventDao.upsert(BabyEventEntity.fromDomain(prof.getFamilyCode(), tombstone));
            broadcastRelayAsync(prof.getFamilyCode(), new RelayEnvelope("event", getDeviceIdSync(), tombstone, null, null));
        });
    }

    public void addMedicationConfig(String name, String dosage, MedicationFrequency frequency, int intervalHours) {
        ioExecutor.execute(() -> {
            FamilyProfile prof = prefsStore.getProfileSync();
            if (prof == null) return;
            MedicationConfig newMed = Validators.sanitizeMedicationConfig(new MedicationConfig(
                    Validators.createDeterministicId("med", prof.getRole()),
                    name, dosage, frequency, intervalHours, false
            ));
            if (newMed == null) return;
            updateSettingsSync(s -> {
                List<MedicationConfig> next = new ArrayList<>(s.getMedications());
                next.add(newMed);
                return s.toBuilder().medications(next).build();
            });
        });
    }

    public void updateMedicationConfig(String id, String name, String dosage, MedicationFrequency frequency, int intervalHours) {
        ioExecutor.execute(() -> updateSettingsSync(s -> {
            List<MedicationConfig> base = s.getMedications();
            List<MedicationConfig> updated = new ArrayList<>();
            for (MedicationConfig m : base) {
                if (m.getId().equals(id)) {
                    MedicationConfig clean = Validators.sanitizeMedicationConfig(
                            new MedicationConfig(id, name, dosage, frequency, intervalHours, m.isArchived())
                    );
                    updated.add(clean != null ? clean : m);
                } else {
                    updated.add(m);
                }
            }
            return s.toBuilder().medications(updated).build();
        }));
    }

    public void deleteMedicationConfig(String id) {
        ioExecutor.execute(() -> updateSettingsSync(s -> {
            List<MedicationConfig> base = s.getMedications();
            List<MedicationConfig> filtered = new ArrayList<>();
            for (MedicationConfig m : base) {
                if (!m.getId().equals(id)) filtered.add(m);
            }
            return s.toBuilder().medications(filtered).build();
        }));
    }

    public String exportBackupJsonBlocking() {
        FamilyProfile prof = prefsStore.getProfileSync();
        if (prof == null) return null;
        try {
            long now = System.currentTimeMillis();
            List<BabyEventEntity> entities = eventDao.getAllForFamily(prof.getFamilyCode());
            List<BabyEvent> active = new ArrayList<>();
            for (BabyEventEntity entity : entities) {
                BabyEvent d = entity.toDomain();
                if (d != null && !d.isDeleted()) active.add(d);
            }
            BackupPayload payload = new BackupPayload(
                    2, now, TimeUtils.toIsoString(now), prof.getFamilyCode(),
                    prefsStore.loadFamilySettings(prof.getFamilyCode()),
                    active
            );
            return JsonCodec.backupPayloadToString(payload);
        } catch (Exception e) {
            return null;
        }
    }

    public int importBackupJsonBlocking(String rawJson) throws Exception {
        FamilyProfile prof = prefsStore.getProfileSync();
        if (prof == null) throw new IllegalStateException("Perfil não configurado.");
        BackupPayload payload = JsonCodec.backupPayloadFromString(rawJson);
        long now = System.currentTimeMillis();
        List<BabyEventEntity> entities = new ArrayList<>();
        for (BabyEvent ev : payload.getEvents()) {
            long nextUpdated = Math.max(ev.getUpdatedAt(), now);
            BabyEvent clean = Validators.sanitizeEvent(ev.toBuilder()
                    .updatedAt(nextUpdated)
                    .updatedAtIso(TimeUtils.toIsoString(nextUpdated))
                    .build());
            if (clean != null) {
                entities.add(BabyEventEntity.fromDomain(prof.getFamilyCode(), clean));
            }
        }
        eventDao.upsertAll(entities);
        updateSettingsSync(ignored -> Validators.normalizeSettings(payload.getSettings()));

        List<BabyEventEntity> stored = eventDao.getAllForFamily(prof.getFamilyCode());
        List<BabyEvent> allEvents = new ArrayList<>();
        for (BabyEventEntity entity : stored) {
            BabyEvent d = entity.toDomain();
            if (d != null) allEvents.add(d);
        }
        broadcastRelayAsync(prof.getFamilyCode(), new RelayEnvelope(
                "snapshot", getDeviceIdSync(), null,
                prefsStore.loadFamilySettings(prof.getFamilyCode()), allEvents
        ));
        return entities.size();
    }

    public void resetAllData() {
        ioExecutor.execute(() -> {
            FamilyProfile prof = prefsStore.getProfileSync();
            if (prof == null) return;
            long now = System.currentTimeMillis();
            List<BabyEventEntity> stored = eventDao.getAllForFamily(prof.getFamilyCode());
            List<BabyEventEntity> tombstones = new ArrayList<>();
            for (BabyEventEntity entity : stored) {
                BabyEvent d = entity.toDomain();
                if (d != null) {
                    tombstones.add(BabyEventEntity.fromDomain(prof.getFamilyCode(), d.toBuilder()
                            .deleted(true)
                            .updatedAt(now)
                            .updatedAtIso(TimeUtils.toIsoString(now))
                            .build()));
                }
            }
            eventDao.upsertAll(tombstones);

            List<MedicationConfig> currentMeds = prefsStore.loadFamilySettings(prof.getFamilyCode()).getMedications();
            FamilySettings fresh = Validators.normalizeSettings(null).toBuilder()
                    .medications(currentMeds)
                    .updatedAt(now)
                    .updatedAtIso(TimeUtils.toIsoString(now))
                    .build();
            prefsStore.saveFamilySettings(prof.getFamilyCode(), fresh);
            List<BabyEvent> allEvents = new ArrayList<>();
            for (BabyEventEntity entity : eventDao.getAllForFamily(prof.getFamilyCode())) {
                BabyEvent event = entity.toDomain();
                if (event != null) allEvents.add(event);
            }
            broadcastRelayAsync(prof.getFamilyCode(), new RelayEnvelope(
                    "snapshot", getDeviceIdSync(), null, fresh, allEvents
            ));
        });
    }

    public ExecutorService getIoExecutor() {
        return ioExecutor;
    }

    public ExecutorService getNetworkExecutor() {
        return networkExecutor;
    }

    public void shutdown() {
        if (reconnectFuture != null) {
            reconnectFuture.cancel(true);
            reconnectFuture = null;
        }
        if (closeSse != null) {
            closeSse.close();
            closeSse = null;
        }
        ioExecutor.shutdownNow();
        networkExecutor.shutdownNow();
        syncScheduler.shutdownNow();
    }
}
