package com.quantumcodeguild.clockcalendar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/**
 * Immutable configuration entry for a single world clock row.
 */
public final class TimeZoneEntry {

    public static final int MAX_LABEL_LENGTH = 32;

    private static final Set<String> VALID_IDS = buildValidIds();

    private final String timeZoneId;
    private final String label;
    private final boolean showAbbrev;
    private final TimeZone timeZone;

    public TimeZoneEntry(String timeZoneId, String label, boolean showAbbrev) {
        if (!isValidTimeZoneId(timeZoneId)) {
            throw new IllegalArgumentException("Invalid time zone ID: " + timeZoneId);
        }
        this.timeZoneId = timeZoneId;
        String cleanLabel = sanitizeLabel(label);
        this.label = cleanLabel.length() > 0 ? cleanLabel : defaultLabelForId(timeZoneId);
        this.showAbbrev = showAbbrev;
        this.timeZone = TimeZone.getTimeZone(timeZoneId);
    }

    private static Set<String> buildValidIds() {
        String[] available = TimeZone.getAvailableIDs();
        Set<String> ids = new HashSet<String>(available.length + 4);
        for (int i = 0; i < available.length; i++) {
            ids.add(available[i]);
        }
        ids.add("UTC");
        ids.add("GMT");
        return Collections.unmodifiableSet(ids);
    }

    public static boolean isValidTimeZoneId(String id) {
        return id != null && id.length() > 0 && VALID_IDS.contains(id);
    }

    public static String sanitizeLabel(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), MAX_LABEL_LENGTH));
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= 0x20 && c != 0x7F) {
                sb.append(c);
            }
        }
        String trimmed = sb.toString().trim();
        if (trimmed.length() > MAX_LABEL_LENGTH) {
            trimmed = trimmed.substring(0, MAX_LABEL_LENGTH).trim();
        }
        return trimmed;
    }

    public static String defaultLabelForId(String timeZoneId) {
        if ("UTC".equals(timeZoneId) || "GMT".equals(timeZoneId)) {
            return "UTC / GMT";
        }
        if ("America/Los_Angeles".equals(timeZoneId)) {
            return "LA";
        }
        if ("Asia/Kolkata".equals(timeZoneId) || "Asia/Calcutta".equals(timeZoneId)) {
            return "INDIA";
        }
        int slash = timeZoneId.lastIndexOf('/');
        String city = (slash >= 0 && slash + 1 < timeZoneId.length())
                ? timeZoneId.substring(slash + 1)
                : timeZoneId;
        city = city.replace('_', ' ').toUpperCase(Locale.US);
        return sanitizeLabel(city);
    }

    public static List<TimeZoneEntry> createDefaults() {
        List<TimeZoneEntry> defaults = new ArrayList<TimeZoneEntry>(3);
        defaults.add(new TimeZoneEntry("UTC", "UTC / GMT", false));
        defaults.add(new TimeZoneEntry("America/Los_Angeles", "LA", true));
        defaults.add(new TimeZoneEntry("Asia/Kolkata", "INDIA", true));
        return defaults;
    }

    public String getTimeZoneId() {
        return timeZoneId;
    }

    public String getLabel() {
        return label;
    }

    public boolean isShowAbbrev() {
        return showAbbrev;
    }

    public TimeZone getTimeZone() {
        return timeZone;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TimeZoneEntry)) {
            return false;
        }
        TimeZoneEntry other = (TimeZoneEntry) o;
        return showAbbrev == other.showAbbrev
                && timeZoneId.equals(other.timeZoneId)
                && label.equals(other.label);
    }

    @Override
    public int hashCode() {
        int result = timeZoneId.hashCode();
        result = 31 * result + label.hashCode();
        result = 31 * result + (showAbbrev ? 1 : 0);
        return result;
    }
}
