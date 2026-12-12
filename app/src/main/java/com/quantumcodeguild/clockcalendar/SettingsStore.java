package com.quantumcodeguild.clockcalendar;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Private SharedPreferences persistence for clock, calendar, and world timezone settings.
 */
public final class SettingsStore {

    public static final int MAX_TIME_ZONES = 8;

    private static final String PREFS_NAME = "clock_calendar_prefs";
    private static final String KEY_MAIN_24H = "main_24h";
    private static final String KEY_WORLD_24H = "world_24h";
    private static final String KEY_SHOW_SECONDS = "show_seconds";
    private static final String KEY_MONDAY_FIRST = "monday_first";
    private static final String KEY_BURN_IN_SHIFT = "burn_in_shift";
    private static final String KEY_KEEP_SCREEN_ON = "keep_screen_on";
    private static final String KEY_TIME_ZONES = "time_zones_json";

    private static final String JSON_ID = "id";
    private static final String JSON_LABEL = "label";
    private static final String JSON_SHOW_ABBREV = "showAbbrev";

    public static final class Config {
        public final boolean main24Hour;
        public final boolean world24Hour;
        public final boolean showSeconds;
        public final boolean weekStartsOnMonday;
        public final boolean burnInShift;
        public final boolean keepScreenOn;
        public final List<TimeZoneEntry> timeZones;

        public Config(
                boolean main24Hour,
                boolean world24Hour,
                boolean showSeconds,
                boolean weekStartsOnMonday,
                boolean burnInShift,
                boolean keepScreenOn,
                List<TimeZoneEntry> timeZones) {
            this.main24Hour = main24Hour;
            this.world24Hour = world24Hour;
            this.showSeconds = showSeconds;
            this.weekStartsOnMonday = weekStartsOnMonday;
            this.burnInShift = burnInShift;
            this.keepScreenOn = keepScreenOn;
            this.timeZones = Collections.unmodifiableList(new ArrayList<TimeZoneEntry>(timeZones));
        }
    }

    private final SharedPreferences prefs;

    public SettingsStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public Config load() {
        boolean main24h = prefs.getBoolean(KEY_MAIN_24H, false);
        boolean world24h = prefs.getBoolean(KEY_WORLD_24H, true);
        boolean showSeconds = prefs.getBoolean(KEY_SHOW_SECONDS, true);
        boolean mondayFirst = prefs.getBoolean(KEY_MONDAY_FIRST, false);
        boolean burnInShift = prefs.getBoolean(KEY_BURN_IN_SHIFT, false);
        boolean keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true);
        List<TimeZoneEntry> zones = loadTimeZones();
        return new Config(
                main24h,
                world24h,
                showSeconds,
                mondayFirst,
                burnInShift,
                keepScreenOn,
                zones);
    }

    public void save(Config config) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(KEY_MAIN_24H, config.main24Hour);
        editor.putBoolean(KEY_WORLD_24H, config.world24Hour);
        editor.putBoolean(KEY_SHOW_SECONDS, config.showSeconds);
        editor.putBoolean(KEY_MONDAY_FIRST, config.weekStartsOnMonday);
        editor.putBoolean(KEY_BURN_IN_SHIFT, config.burnInShift);
        editor.putBoolean(KEY_KEEP_SCREEN_ON, config.keepScreenOn);
        editor.putString(KEY_TIME_ZONES, serializeTimeZones(config.timeZones));
        editor.commit();
    }

    private List<TimeZoneEntry> loadTimeZones() {
        if (!prefs.contains(KEY_TIME_ZONES)) {
            return TimeZoneEntry.createDefaults();
        }
        String raw = prefs.getString(KEY_TIME_ZONES, null);
        if (raw == null || raw.length() == 0) {
            return Collections.emptyList();
        }
        List<TimeZoneEntry> result = new ArrayList<TimeZoneEntry>();
        try {
            JSONArray array = new JSONArray(raw);
            int limit = Math.min(array.length(), MAX_TIME_ZONES);
            for (int i = 0; i < limit; i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) {
                    continue;
                }
                String id = obj.optString(JSON_ID, "");
                if (!TimeZoneEntry.isValidTimeZoneId(id)) {
                    continue;
                }
                String label = obj.optString(JSON_LABEL, "");
                boolean showAbbrev = obj.optBoolean(JSON_SHOW_ABBREV, true);
                result.add(new TimeZoneEntry(id, label, showAbbrev));
            }
        } catch (JSONException e) {
            return TimeZoneEntry.createDefaults();
        }
        return result;
    }

    private static String serializeTimeZones(List<TimeZoneEntry> entries) {
        JSONArray array = new JSONArray();
        int limit = Math.min(entries.size(), MAX_TIME_ZONES);
        for (int i = 0; i < limit; i++) {
            TimeZoneEntry entry = entries.get(i);
            try {
                JSONObject obj = new JSONObject();
                obj.put(JSON_ID, entry.getTimeZoneId());
                obj.put(JSON_LABEL, entry.getLabel());
                obj.put(JSON_SHOW_ABBREV, entry.isShowAbbrev());
                array.put(obj);
            } catch (JSONException ignored) {
                // Standard strings/booleans cannot trigger JSONException.
            }
        }
        return array.toString();
    }
}
