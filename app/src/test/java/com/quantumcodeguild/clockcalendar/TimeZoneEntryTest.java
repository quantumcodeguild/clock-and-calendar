package com.quantumcodeguild.clockcalendar;

import java.util.List;

/**
 * Pure-Java unit tests for TimeZoneEntry validation, sanitization, and defaults.
 */
public final class TimeZoneEntryTest {

    public static void runAll() {
        testValidAndInvalidTimeZoneIds();
        testLabelSanitization();
        testDefaults();
        testConstructorRejectsInvalidId();
    }

    private static void testValidAndInvalidTimeZoneIds() {
        TestRunner.assertTrue("UTC should be valid", TimeZoneEntry.isValidTimeZoneId("UTC"));
        TestRunner.assertTrue("America/Los_Angeles should be valid",
                TimeZoneEntry.isValidTimeZoneId("America/Los_Angeles"));
        TestRunner.assertTrue("Asia/Kolkata should be valid",
                TimeZoneEntry.isValidTimeZoneId("Asia/Kolkata"));
        TestRunner.assertTrue("Empty ID should be invalid", !TimeZoneEntry.isValidTimeZoneId(""));
        TestRunner.assertTrue("Null ID should be invalid", !TimeZoneEntry.isValidTimeZoneId(null));
        TestRunner.assertTrue("Unknown ID should be invalid",
                !TimeZoneEntry.isValidTimeZoneId("Mars/Olympus_Mons"));
    }

    private static void testLabelSanitization() {
        TestRunner.assertEquals("Trim & strip control chars",
                "NYC", TimeZoneEntry.sanitizeLabel("  \nNYC\t\r "));
        TestRunner.assertEquals("Null becomes empty",
                "", TimeZoneEntry.sanitizeLabel(null));

        String longLabel = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        String sanitized = TimeZoneEntry.sanitizeLabel(longLabel);
        TestRunner.assertEquals("Clamp to MAX_LABEL_LENGTH",
                TimeZoneEntry.MAX_LABEL_LENGTH, sanitized.length());
    }

    private static void testDefaults() {
        List<TimeZoneEntry> defaults = TimeZoneEntry.createDefaults();
        TestRunner.assertEquals("3 default zones", 3, defaults.size());
        TestRunner.assertEquals("UTC", defaults.get(0).getTimeZoneId());
        TestRunner.assertEquals("UTC / GMT", defaults.get(0).getLabel());
        TestRunner.assertTrue("UTC hides duplicate abbrev", !defaults.get(0).isShowAbbrev());

        TestRunner.assertEquals("America/Los_Angeles", defaults.get(1).getTimeZoneId());
        TestRunner.assertEquals("LA", defaults.get(1).getLabel());
        TestRunner.assertTrue("LA shows PST/PDT", defaults.get(1).isShowAbbrev());

        TestRunner.assertEquals("Asia/Kolkata", defaults.get(2).getTimeZoneId());
        TestRunner.assertEquals("INDIA", defaults.get(2).getLabel());
        TestRunner.assertTrue("INDIA shows IST", defaults.get(2).isShowAbbrev());
    }

    private static void testConstructorRejectsInvalidId() {
        boolean threw = false;
        try {
            new TimeZoneEntry("Invalid/Zone", "BAD", false);
        } catch (IllegalArgumentException expected) {
            threw = true;
        }
        TestRunner.assertTrue("Constructor must reject invalid zone ID", threw);
    }
}
