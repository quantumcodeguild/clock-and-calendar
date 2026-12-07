package com.quantumcodeguild.clockcalendar;

import java.util.Calendar;
import java.util.GregorianCalendar;

/**
 * Pure-Java builder for month calendar grids (current, previous, and next months).
 */
public final class CalendarMonthBuilder {

    private static final String[] MONTHS_FULL = {
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
    };

    private static final String[] MONTHS_SHORT_UPPER = {
            "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
            "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    };

    private static final String[] HEADERS_SUN_FULL = {"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"};
    private static final String[] HEADERS_MON_FULL = {"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"};

    private static final String[] HEADERS_SUN_SHORT = {"S", "M", "T", "W", "T", "F", "S"};
    private static final String[] HEADERS_MON_SHORT = {"M", "T", "W", "T", "F", "S", "S"};

    private CalendarMonthBuilder() {
    }

    public static final class MonthGrid {
        public final int year;
        public final int month; // 0-based
        public final String title;
        public final String[] weekdayHeaders;
        public final int[][] cells; // [6][7], 0 = empty cell
        public final int rowCount;
        public final int highlightDay;
        public final int highlightRow;
        public final int highlightCol;

        MonthGrid(
                int year,
                int month,
                String title,
                String[] weekdayHeaders,
                int[][] cells,
                int rowCount,
                int highlightDay,
                int highlightRow,
                int highlightCol) {
            this.year = year;
            this.month = month;
            this.title = title;
            this.weekdayHeaders = weekdayHeaders;
            this.cells = cells;
            this.rowCount = rowCount;
            this.highlightDay = highlightDay;
            this.highlightRow = highlightRow;
            this.highlightCol = highlightCol;
        }
    }

    public static MonthGrid build(
            int year,
            int month0Based,
            int highlightDay,
            boolean weekStartsOnMonday,
            boolean compact) {

        GregorianCalendar cal = new GregorianCalendar(year, month0Based, 1);
        int normalizedYear = cal.get(Calendar.YEAR);
        int normalizedMonth = cal.get(Calendar.MONTH);
        int firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK); // 1=Sun .. 7=Sat
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

        int leadingEmpty;
        if (weekStartsOnMonday) {
            leadingEmpty = (firstDayOfWeek - Calendar.MONDAY + 7) % 7;
        } else {
            leadingEmpty = firstDayOfWeek - Calendar.SUNDAY;
        }

        int[][] cells = new int[6][7];
        int day = 1;
        int rowCount = 0;
        int highlightRow = -1;
        int highlightCol = -1;

        for (int r = 0; r < 6; r++) {
            boolean rowHasDay = false;
            for (int c = 0; c < 7; c++) {
                if ((r == 0 && c < leadingEmpty) || day > daysInMonth) {
                    cells[r][c] = 0;
                } else {
                    cells[r][c] = day;
                    if (day == highlightDay) {
                        highlightRow = r;
                        highlightCol = c;
                    }
                    day++;
                    rowHasDay = true;
                }
            }
            if (rowHasDay || r == 0) {
                rowCount = r + 1;
            }
        }

        String title = compact
                ? MONTHS_SHORT_UPPER[normalizedMonth] + " " + normalizedYear
                : MONTHS_FULL[normalizedMonth] + " " + normalizedYear;

        String[] headers;
        if (compact) {
            headers = weekStartsOnMonday ? HEADERS_MON_SHORT : HEADERS_SUN_SHORT;
        } else {
            headers = weekStartsOnMonday ? HEADERS_MON_FULL : HEADERS_SUN_FULL;
        }

        return new MonthGrid(
                normalizedYear,
                normalizedMonth,
                title,
                headers,
                cells,
                rowCount,
                highlightDay,
                highlightRow,
                highlightCol);
    }

    public static MonthGrid buildRelative(
            int baseYear,
            int baseMonth0Based,
            int monthOffset,
            boolean weekStartsOnMonday,
            boolean compact) {
        GregorianCalendar cal = new GregorianCalendar(baseYear, baseMonth0Based + monthOffset, 1);
        return build(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                -1,
                weekStartsOnMonday,
                compact);
    }
}
