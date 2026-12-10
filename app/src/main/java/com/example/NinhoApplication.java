package com.example;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.example.data.NinhoRepository;
import com.example.data.local.NinhoDatabase;
import com.example.data.local.PreferencesStore;
import com.example.data.sync.CloudRelayClient;
import com.example.domain.TimeUtils;
import com.example.model.ThemePreference;
import com.example.notifications.NurseryNotifier;

public class NinhoApplication extends Application {
    private NinhoDatabase database;
    private PreferencesStore preferencesStore;
    private CloudRelayClient cloudRelayClient;
    private NinhoRepository repository;

    @Override
    public void onCreate() {
        super.onCreate();
        NurseryNotifier.ensureChannel(this);
        database = NinhoDatabase.build(this);
        preferencesStore = new PreferencesStore(this);
        applyInitialNightMode(preferencesStore.getThemePreferenceSync());
        cloudRelayClient = new CloudRelayClient();
        repository = new NinhoRepository(
                this,
                database.babyEventDao(),
                preferencesStore,
                cloudRelayClient
        );
    }

    private static void applyInitialNightMode(ThemePreference pref) {
        int mode;
        if (pref == ThemePreference.DARK) {
            mode = AppCompatDelegate.MODE_NIGHT_YES;
        } else if (pref == ThemePreference.AUTO) {
            mode = TimeUtils.isNightHour(System.currentTimeMillis())
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO;
        } else {
            mode = AppCompatDelegate.MODE_NIGHT_NO;
        }
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public NinhoRepository getRepository() {
        return repository;
    }

    public PreferencesStore getPreferencesStore() {
        return preferencesStore;
    }
}
