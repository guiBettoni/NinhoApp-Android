package com.example.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class BabyCareConstants {
    private BabyCareConstants() {}

    public static final String APP_BABY_DEFAULT_NAME = "bebê";
    public static final String RELAY_BASE_URL = "https://ntfy.sh";
    public static final String RELAY_POLL_SINCE = "24h";
    public static final long NEW_EVENT_WINDOW_MS = 60_000L;

    public static final int DEFAULT_FEEDING_INTERVAL_MIN = 180;
    public static final int MIN_CUSTOM_INTERVAL_MIN = 30;
    public static final int MAX_CUSTOM_INTERVAL_MIN = 720;
    public static final int DEFAULT_LUFTAL_INTERVAL_HOURS = 8;
    public static final long UNDO_WINDOW_MS = 5_000L;
    public static final long TOAST_DEFAULT_MS = 4_500L;
    public static final long FEEDBACK_BADGE_MS = 1_800L;
    public static final long ALERT_FIRE_WINDOW_MS = 60_000L;
    public static final long CLOCK_TICK_MS = 1_000L;

    public static final List<Integer> FEEDING_INTERVAL_PRESETS_MIN =
            Collections.unmodifiableList(Arrays.asList(120, 150, 180, 210, 240));
    public static final List<Integer> SNOOZE_PRESETS_MIN =
            Collections.unmodifiableList(Arrays.asList(10, 15));
    public static final List<Integer> BOTTLE_VOLUME_PRESETS_ML =
            Collections.unmodifiableList(Arrays.asList(30, 60, 90, 120, 150));
    public static final List<Integer> PUMP_VOLUME_PRESETS_ML =
            Collections.unmodifiableList(Arrays.asList(40, 60, 80, 100, 120));

}
