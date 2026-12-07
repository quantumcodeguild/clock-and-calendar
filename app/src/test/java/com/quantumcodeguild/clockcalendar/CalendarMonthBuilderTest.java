package com.quantumcodeguild.clockcalendar;

import java.util.Calendar;

/**
 * Pure-Java unit tests for CalendarMonthBuilder.
 */
public final class CalendarMonthBuilderTest {

    public static void runAll() {
        testDecember2026SundayStart();
        testDecember2026MondayStart();
        testYearWrapAroundPrevAndNext();
        testFourRowFebruary2026();
        testLeapYearFebruary2024();
    }

    private static void testDecember2026SundayStart() {
        // Dec 1, 2026 is Tuesday (col 2 in Sunday-first grid)
        CalendarMonthBuilder.MonthGrid grid =
                CalendarMonthBuilder.build(2026, Calendar.DECEMBER, 2, false, false);
        TestRunner.assertEquals("December 2026", grid.title);
        TestRunner.assertEquals("Su", grid.weekdayHeaders[0]);
        TestRunner.assertEquals(5, grid.rowCount);
        TestRunner.assertEquals(0, grid.cells[0][0]);
        TestRunner.assertEquals(0, grid.cells[0][1]);
        TestRunner.assertEquals(1, grid.cells[0][2]);
        TestRunner.assertEquals(2, grid.cells[0][3]);
        TestRunner.assertEquals(31, grid.cells[4][4]);
        TestRunner.assertEquals(0, grid.cells[4][5]);
        TestRunner.assertEquals("Highlight row for Dec 2", 0, grid.highlightRow);
        TestRunner.assertEquals("Highlight col for Dec 2", 3, grid.highlightCol);
    }

    private static void testDecember2026MondayStart() {
        // Dec 1, 2026 is Tuesday (col 1 in Monday-first grid)
        CalendarMonthBuilder.MonthGrid grid =
                CalendarMonthBuilder.build(2026, Calendar.DECEMBER, 2, true, false);
        TestRunner.assertEquals("Mo", grid.weekdayHeaders[0]);
        TestRunner.assertEquals(0, grid.cells[0][0]);
        TestRunner.assertEquals(1, grid.cells[0][1]);
        TestRunner.assertEquals(2, grid.cells[0][2]);
        TestRunner.assertEquals(0, grid.highlightRow);
        TestRunner.assertEquals(2, grid.highlightCol);
    }

    private static void testYearWrapAroundPrevAndNext() {
        CalendarMonthBuilder.MonthGrid prevFromJan =
                CalendarMonthBuilder.buildRelative(2026, Calendar.JANUARY, -1, false, true);
        TestRunner.assertEquals("DEC 2025", prevFromJan.title);
        TestRunner.assertEquals(2025, prevFromJan.year);
        TestRunner.assertEquals(Calendar.DECEMBER, prevFromJan.month);
        TestRunner.assertEquals(-1, prevFromJan.highlightRow);

        CalendarMonthBuilder.MonthGrid nextFromDec =
                CalendarMonthBuilder.buildRelative(2026, Calendar.DECEMBER, 1, false, true);
        TestRunner.assertEquals("JAN 2027", nextFromDec.title);
        TestRunner.assertEquals(2027, nextFromDec.year);
        TestRunner.assertEquals(Calendar.JANUARY, nextFromDec.month);
    }

    private static void testFourRowFebruary2026() {
        // Feb 1, 2026 is Sunday and Feb 2026 has 28 days -> exact 4 rows in Sunday-first
        CalendarMonthBuilder.MonthGrid feb2026 =
                CalendarMonthBuilder.build(2026, Calendar.FEBRUARY, -1, false, false);
        TestRunner.assertEquals(4, feb2026.rowCount);
        TestRunner.assertEquals(1, feb2026.cells[0][0]);
        TestRunner.assertEquals(28, feb2026.cells[3][6]);
    }

    private static void testLeapYearFebruary2024() {
        CalendarMonthBuilder.MonthGrid feb2024 =
                CalendarMonthBuilder.build(2024, Calendar.FEBRUARY, 29, false, false);
        TestRunner.assertEquals(5, feb2024.rowCount);
        TestRunner.assertEquals(29, feb2024.cells[4][4]);
        TestRunner.assertEquals(4, feb2024.highlightRow);
        TestRunner.assertEquals(4, feb2024.highlightCol);
    }
}
