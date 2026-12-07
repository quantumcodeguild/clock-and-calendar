package com.quantumcodeguild.clockcalendar;

/**
 * Dependency-free pure-Java test runner.
 */
public final class TestRunner {

    private static int assertions = 0;

    public static void main(String[] args) {
        TimeZoneEntryTest.runAll();
        ClockFormatterTest.runAll();
        CalendarMonthBuilderTest.runAll();
        System.out.println("ALL TESTS PASSED (" + assertions + " assertions)");
    }

    public static void assertTrue(String message, boolean condition) {
        assertions++;
        if (!condition) {
            throw new AssertionError("Assertion failed: " + message);
        }
    }

    public static void assertEquals(Object expected, Object actual) {
        assertEquals("Values differ", expected, actual);
    }

    public static void assertEquals(String message, Object expected, Object actual) {
        assertions++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " - expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
