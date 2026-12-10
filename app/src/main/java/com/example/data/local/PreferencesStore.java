package com.example.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.domain.Validators;
import com.example.model.FamilyProfile;
import com.example.model.FamilySettings;
import com.example.model.JsonCodec;
import com.example.model.ThemePreference;

public final class PreferencesStore {
    private static final String PREFS_NAME = "ninho_prefs_v1";
    private static final String KEY_PROFILE = "ninho_family_profile_v1";
    private static final String KEY_DEVICE_ID = "ninho_device_id_v1";
    private static final String KEY_SOUND_MUTED = "ninho_sound_muted_v1";
    private static final String KEY_THEME_PREF = "ninho_theme_pref_v1";
    private static final String KEY_NOTIFICATIONS_ENABLED = "ninho_notifications_enabled_v1";

    private final SharedPreferences prefs;

    private final MutableLiveData<FamilyProfile> profileLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> soundMutedLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> notificationsEnabledLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<ThemePreference> themePreferenceLiveData = new MutableLiveData<>(ThemePreference.LIGHT);
    private final MutableLiveData<FamilySettings> settingsLiveData = new MutableLiveData<>(Validators.normalizeSettings(null));

    private volatile FamilyProfile cachedProfile;
    private volatile ThemePreference cachedThemePreference;
    private final java.util.concurrent.ConcurrentHashMap<String, FamilySettings> settingsCache =
            new java.util.concurrent.ConcurrentHashMap<>();

    public PreferencesStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        FamilyProfile initialProfile = readProfileFromPrefs();
        this.cachedProfile = initialProfile;
        ThemePreference initialTheme = ThemePreference.fromWire(prefs.getString(KEY_THEME_PREF, "light"));
        this.cachedThemePreference = initialTheme;

        profileLiveData.setValue(initialProfile);
        soundMutedLiveData.setValue(prefs.getBoolean(KEY_SOUND_MUTED, false));
        notificationsEnabledLiveData.setValue(prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, false));
        themePreferenceLiveData.setValue(initialTheme);
        if (initialProfile != null) {
            FamilySettings initialSettings = loadFamilySettings(initialProfile.getFamilyCode());
            settingsLiveData.setValue(initialSettings);
        }
    }

    public LiveData<FamilyProfile> getProfile() { return profileLiveData; }
    public LiveData<Boolean> getSoundMuted() { return soundMutedLiveData; }
    public LiveData<Boolean> getNotificationsEnabled() { return notificationsEnabledLiveData; }
    public LiveData<ThemePreference> getThemePreference() { return themePreferenceLiveData; }
    public LiveData<FamilySettings> getSettings() { return settingsLiveData; }

    public FamilyProfile getProfileSync() {
        return cachedProfile;
    }

    public ThemePreference getThemePreferenceSync() {
        return cachedThemePreference;
    }

    public synchronized String getOrCreateDeviceId() {
        String existing = prefs.getString(KEY_DEVICE_ID, null);
        if (existing != null && !existing.trim().isEmpty()) return existing;
        String created = Validators.createDeterministicId("dev", null);
        prefs.edit().putString(KEY_DEVICE_ID, created).apply();
        return created;
    }

    public synchronized void saveProfile(FamilyProfile profile) {
        FamilyProfile validated = Validators.validateProfile(profile);
        if (validated == null) return;
        try {
            prefs.edit().putString(KEY_PROFILE, JsonCodec.profileToJson(validated).toString()).commit();
            cachedProfile = validated;
            profileLiveData.postValue(validated);
            settingsLiveData.postValue(loadFamilySettings(validated.getFamilyCode()));
        } catch (Exception ignored) {
        }
    }

    public synchronized void saveFamilySettings(String familyCode, FamilySettings settings) {
        FamilySettings normalized = Validators.normalizeSettings(settings);
        String key = settingsKey(familyCode);
        try {
            prefs.edit()
                    .putString(key, JsonCodec.settingsToJson(normalized).toString())
                    .commit();
            settingsCache.put(key, normalized);
            FamilyProfile active = cachedProfile;
            if (active != null && active.getFamilyCode().equalsIgnoreCase(familyCode.trim())) {
                settingsLiveData.postValue(normalized);
            }
        } catch (Exception ignored) {
        }
    }

    public FamilySettings loadFamilySettings(String familyCode) {
        String key = settingsKey(familyCode);
        FamilySettings cached = settingsCache.get(key);
        if (cached != null) return cached;
        String raw = prefs.getString(key, null);
        FamilySettings loaded = raw == null
                ? Validators.normalizeSettings(null)
                : Validators.normalizeSettings(JsonCodec.settingsFromString(raw));
        settingsCache.put(key, loaded);
        return loaded;
    }

    public void setSoundMuted(boolean muted) {
        prefs.edit().putBoolean(KEY_SOUND_MUTED, muted).apply();
        soundMutedLiveData.postValue(muted);
    }

    public void setNotificationsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply();
        notificationsEnabledLiveData.postValue(enabled);
    }

    public void setThemePreference(ThemePreference pref) {
        cachedThemePreference = pref;
        prefs.edit().putString(KEY_THEME_PREF, pref.getWire()).apply();
        themePreferenceLiveData.postValue(pref);
    }

    public synchronized void clearAll() {
        prefs.edit().clear().commit();
        cachedProfile = null;
        cachedThemePreference = ThemePreference.LIGHT;
        settingsCache.clear();
        profileLiveData.setValue(null);
        soundMutedLiveData.setValue(false);
        notificationsEnabledLiveData.setValue(false);
        themePreferenceLiveData.setValue(ThemePreference.LIGHT);
        settingsLiveData.setValue(Validators.normalizeSettings(null));
    }

    private FamilyProfile readProfileFromPrefs() {
        String raw = prefs.getString(KEY_PROFILE, null);
        if (raw == null) return null;
        return Validators.validateProfile(JsonCodec.profileFromJson(raw));
    }

    private static String settingsKey(String code) {
        return "ninho_family_settings_v1_" + code.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
