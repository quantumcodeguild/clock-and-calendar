package com.quantumcodeguild.clockcalendar;

import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.TimeZone;

/**
 * Pure-Java unit tests for ClockFormatter.
 */
public final class ClockFormatterTest {

    public static void runAll() {
        test12HourFormatting();
        test24HourAndNoSeconds();
        testDateHeaderFormatting();
        testDstZoneAbbreviations();
        testUtcOffsetFormatting();
    }

    private static void test12HourFormatting() {
        Calendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        StringBuilder sb = new StringBuilder();
        ClockFormatter.FormattedTime out = new ClockFormatter.FormattedTime();

        // 2026-12-03 00:05:09 UTC -> 12:05:09 AM
        long midnight = utcEpoch(2026, Calendar.DECEMBER, 3, 0, 5, 9);
        ClockFormatter.formatTime(
                midnight, TimeZone.getTimeZone("UTC"), cal, false, true, false, sb, out);
        TestRunner.assertEquals("12:05:09", out.timeText);
        TestRunner.assertEquals("AM", out.amPmText);

        // 2026-12-03 15:42:01 UTC -> 3:42:01 PM
        long afternoon = utcEpoch(2026, Calendar.DECEMBER, 3, 15, 42, 1);
        ClockFormatter.formatTime(
                afternoon, TimeZone.getTimeZone("UTC"), cal, false, true, false, sb, out);
        TestRunner.assertEquals("3:42:01", out.timeText);
        TestRunner.assertEquals("PM", out.amPmText);
    }

    private static void test24HourAndNoSeconds() {
        Calendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        StringBuilder sb = new StringBuilder();
        ClockFormatter.FormattedTime out = new ClockFormatter.FormattedTime();

        long morning = utcEpoch(2026, Calendar.DECEMBER, 3, 7, 9, 45);
        ClockFormatter.formatTime(
                morning, TimeZone.getTimeZone("UTC"), cal, true, true, false, sb, out);
        TestRunner.assertEquals("07:09:45", out.timeText);
        TestRunner.assertEquals("", out.amPmText);

        ClockFormatter.formatTime(
                morning, TimeZone.getTimeZone("UTC"), cal, true, false, false, sb, out);
        TestRunner.assertEquals("07:09", out.timeText);
        TestRunner.assertEquals("", out.amPmText);
    }

    private static void testDateHeaderFormatting() {
        Calendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        StringBuilder sb = new StringBuilder();

        // 2026-12-02 is a Wednesday
        long dec2 = utcEpoch(2026, Calendar.DECEMBER, 2, 12, 0, 0);
        String header = ClockFormatter.formatDateHeader(dec2, TimeZone.getTimeZone("UTC"), cal, sb);
        TestRunner.assertEquals("WEDNESDAY, DEC 2", header);
    }

    private static void testDstZoneAbbreviations() {
        Date scratchDate = new Date();
        TimeZoneEntry la = new TimeZoneEntry("America/Los_Angeles", "LA", true);
        TimeZoneEntry india = new TimeZoneEntry("Asia/Kolkata", "INDIA", true);
        TimeZoneEntry utc = new TimeZoneEntry("UTC", "UTC / GMT", false);

        long winter = utcEpoch(2026, Calendar.JANUARY, 15, 12, 0, 0);
        long summer = utcEpoch(2026, Calendar.JULY, 15, 12, 0, 0);

        TestRunner.assertEquals("LA (PST)",
                ClockFormatter.formatZoneDisplayLabel(la, winter, scratchDate));
        TestRunner.assertEquals("LA (PDT)",
                ClockFormatter.formatZoneDisplayLabel(la, summer, scratchDate));
        TestRunner.assertEquals("INDIA (IST)",
                ClockFormatter.formatZoneDisplayLabel(india, winter, scratchDate));
        TestRunner.assertEquals("UTC / GMT",
                ClockFormatter.formatZoneDisplayLabel(utc, winter, scratchDate));
    }

    private static void testUtcOffsetFormatting() {
        long winter = utcEpoch(2026, Calendar.JANUARY, 15, 12, 0, 0);
        TestRunner.assertEquals("UTC+05:30",
                ClockFormatter.formatUtcOffset(TimeZone.getTimeZone("Asia/Kolkata"), winter));
        TestRunner.assertEquals("UTC-08:00",
                ClockFormatter.formatUtcOffset(TimeZone.getTimeZone("America/Los_Angeles"), winter));
    }

    private static long utcEpoch(int year, int month, int day, int hour, int min, int sec) {
        Calendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        cal.clear();
        cal.set(year, month, day, hour, min, sec);
        return cal.getTimeInMillis();
    }
}
