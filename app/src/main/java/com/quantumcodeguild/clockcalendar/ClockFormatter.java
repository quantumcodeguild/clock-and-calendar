package com.quantumcodeguild.clockcalendar;

import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Pure-Java time, date, and timezone label formatting compatible with Android API 10+.
 */
public final class ClockFormatter {

    private static final String[] WEEKDAYS_UPPER = {
            "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"
    };

    private static final String[] MONTHS_SHORT_UPPER = {
            "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
            "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    };

    /**
     * Explicit short abbreviations for common zones whose ICU short display names
     * vary on older Android (e.g., Gingerbread returning GMT+05:30 for Asia/Kolkata).
     */
    private static final Map<String, String[]> ZONE_ABBREV_OVERRIDES = buildAbbrevOverrides();

    private ClockFormatter() {
    }

    private static Map<String, String[]> buildAbbrevOverrides() {
        Map<String, String[]> m = new HashMap<String, String[]>();
        m.put("UTC", new String[]{"UTC", "UTC"});
        m.put("GMT", new String[]{"GMT", "GMT"});
        m.put("America/Los_Angeles", new String[]{"PST", "PDT"});
        m.put("America/Denver", new String[]{"MST", "MDT"});
        m.put("America/Phoenix", new String[]{"MST", "MST"});
        m.put("America/Chicago", new String[]{"CST", "CDT"});
        m.put("America/New_York", new String[]{"EST", "EDT"});
        m.put("America/Toronto", new String[]{"EST", "EDT"});
        m.put("America/Vancouver", new String[]{"PST", "PDT"});
        m.put("America/Anchorage", new String[]{"AKST", "AKDT"});
        m.put("Pacific/Honolulu", new String[]{"HST", "HST"});
        m.put("Europe/London", new String[]{"GMT", "BST"});
        m.put("Europe/Paris", new String[]{"CET", "CEST"});
        m.put("Europe/Berlin", new String[]{"CET", "CEST"});
        m.put("Asia/Kolkata", new String[]{"IST", "IST"});
        m.put("Asia/Calcutta", new String[]{"IST", "IST"});
        m.put("Asia/Tokyo", new String[]{"JST", "JST"});
        m.put("Asia/Shanghai", new String[]{"CST", "CST"});
        m.put("Asia/Singapore", new String[]{"SGT", "SGT"});
        m.put("Australia/Sydney", new String[]{"AEST", "AEDT"});
        m.put("Pacific/Auckland", new String[]{"NZST", "NZDT"});
        return Collections.unmodifiableMap(m);
    }

    /**
     * Mutable holder so callers in UI draw loops can reuse a single instance without allocating.
     */
    public static final class FormattedTime {
        public String timeText = "";
        public String amPmText = "";
    }

    public static void formatTime(
            long epochMs,
            TimeZone tz,
            Calendar scratchCal,
            boolean use24Hour,
            boolean showSeconds,
            boolean padHourIn12Hour,
            StringBuilder scratchSb,
            FormattedTime out) {

        scratchCal.setTimeZone(tz);
        scratchCal.setTimeInMillis(epochMs);

        int hour24 = scratchCal.get(Calendar.HOUR_OF_DAY);
        int minute = scratchCal.get(Calendar.MINUTE);
        int second = scratchCal.get(Calendar.SECOND);

        scratchSb.setLength(0);

        if (use24Hour) {
            appendTwoDigits(scratchSb, hour24);
            out.amPmText = "";
        } else {
            int hour12 = hour24 % 12;
            if (hour12 == 0) {
                hour12 = 12;
            }
            if (padHourIn12Hour) {
                appendTwoDigits(scratchSb, hour12);
            } else {
                scratchSb.append(hour12);
            }
            out.amPmText = hour24 >= 12 ? "PM" : "AM";
        }

        scratchSb.append(':');
        appendTwoDigits(scratchSb, minute);

        if (showSeconds) {
            scratchSb.append(':');
            appendTwoDigits(scratchSb, second);
        }

        out.timeText = scratchSb.toString();
    }

    public static String formatDateHeader(
            long epochMs,
            TimeZone tz,
            Calendar scratchCal,
            StringBuilder scratchSb) {
        scratchCal.setTimeZone(tz);
        scratchCal.setTimeInMillis(epochMs);

        int dayOfWeek = scratchCal.get(Calendar.DAY_OF_WEEK); // 1=Sunday..7=Saturday
        int month = scratchCal.get(Calendar.MONTH);
        int dayOfMonth = scratchCal.get(Calendar.DAY_OF_MONTH);

        scratchSb.setLength(0);
        scratchSb.append(WEEKDAYS_UPPER[dayOfWeek - Calendar.SUNDAY]);
        scratchSb.append(", ");
        scratchSb.append(MONTHS_SHORT_UPPER[month]);
        scratchSb.append(' ');
        scratchSb.append(dayOfMonth);
        return scratchSb.toString();
    }

    public static String getZoneAbbreviation(TimeZone tz, long epochMs, Date scratchDate) {
        scratchDate.setTime(epochMs);
        boolean inDst = tz.inDaylightTime(scratchDate);
        String[] override = ZONE_ABBREV_OVERRIDES.get(tz.getID());
        if (override != null) {
            return inDst ? override[1] : override[0];
        }
        String shortName = tz.getDisplayName(inDst, TimeZone.SHORT, Locale.US);
        return shortName != null ? shortName.toUpperCase(Locale.US) : tz.getID();
    }

    public static String formatZoneDisplayLabel(
            TimeZoneEntry entry,
            long epochMs,
            Date scratchDate) {
        String label = entry.getLabel();
        if (!entry.isShowAbbrev()) {
            return label;
        }
        String abbrev = getZoneAbbreviation(entry.getTimeZone(), epochMs, scratchDate);
        if (abbrev.length() == 0 || label.endsWith(")")) {
            return label;
        }
        return label + " (" + abbrev + ")";
    }

    public static String formatUtcOffset(TimeZone tz, long epochMs) {
        int offsetMs = tz.getOffset(epochMs);
        char sign = offsetMs < 0 ? '-' : '+';
        int absMinutes = Math.abs(offsetMs) / 60000;
        int hours = absMinutes / 60;
        int minutes = absMinutes % 60;
        StringBuilder sb = new StringBuilder(9);
        sb.append("UTC").append(sign);
        appendTwoDigits(sb, hours);
        sb.append(':');
        appendTwoDigits(sb, minutes);
        return sb.toString();
    }

    private static void appendTwoDigits(StringBuilder sb, int value) {
        if (value < 10) {
            sb.append('0');
        }
        sb.append(value);
    }
}
