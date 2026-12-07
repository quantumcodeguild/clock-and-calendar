package com.quantumcodeguild.clockcalendar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Custom Canvas view rendering the high-contrast always-on clock, world time zones,
 * and previous/current/next month calendars with minimal allocations per tick.
 */
public final class DashboardView extends View {

    public interface OnSettingsClickListener {
        void onSettingsClicked();
    }

    private static final int COLOR_BG = Color.BLACK;
    private static final int COLOR_PRIMARY = Color.WHITE;
    private static final int COLOR_MUTED = Color.rgb(170, 170, 170);   // #AAAAAA
    private static final int COLOR_DIVIDER = Color.rgb(85, 85, 85);    // #555555
    private static final int COLOR_GEAR = Color.rgb(72, 72, 72);       // Subtle corner icon
    private static final int COLOR_GEAR_PRESSED = Color.rgb(190, 190, 190);

    private static final Typeface SANS_BOLD = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
    private static final Typeface SANS_NORMAL = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);

    // Pre-allocated drawing paints
    private final Paint bgPaint = new Paint();
    private final Paint clockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint amPmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tzTimePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tzLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint calTitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint calHeaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint calDayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint calTodayBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint calTodayTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Pre-allocated scratch buffers
    private final Calendar scratchCal = new GregorianCalendar();
    private final Date scratchDate = new Date();
    private final StringBuilder scratchSb = new StringBuilder(32);
    private final ClockFormatter.FormattedTime scratchTime = new ClockFormatter.FormattedTime();
    private final RectF todayRect = new RectF();
    private final RectF settingsHitRect = new RectF();

    // State
    private SettingsStore.Config config;
    private String mainTimeText = "--:--:--";
    private String mainAmPmText = "";
    private String dateHeaderText = "";
    private String[] tzTimes = new String[0];
    private String[] tzLabels = new String[0];

    private int cachedDayKey = -1;
    private boolean cachedWeekStartsOnMonday = false;
    private CalendarMonthBuilder.MonthGrid currentGrid;
    private CalendarMonthBuilder.MonthGrid prevGrid;
    private CalendarMonthBuilder.MonthGrid nextGrid;

    private long lastShiftMinute = -1;
    private int burnInShiftX = 0;
    private int burnInShiftY = 0;

    private OnSettingsClickListener settingsListener;
    private boolean gearPressed = false;
    private float gearCenterX = 0f;
    private float gearCenterY = 0f;
    private float gearRadius = 0f;
    private final float density;

    public DashboardView(Context context) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        setKeepScreenOn(true);
        setFocusable(true);
        initPaints();
        this.config = new SettingsStore.Config(
                false, true, true, false, false, TimeZoneEntry.createDefaults());
        updateNow(System.currentTimeMillis());
    }

    private void initPaints() {
        bgPaint.setColor(COLOR_BG);
        bgPaint.setStyle(Paint.Style.FILL);

        clockPaint.setColor(COLOR_PRIMARY);
        clockPaint.setTypeface(SANS_BOLD);
        clockPaint.setTextAlign(Paint.Align.LEFT);

        amPmPaint.setColor(COLOR_PRIMARY);
        amPmPaint.setTypeface(SANS_BOLD);
        amPmPaint.setTextAlign(Paint.Align.LEFT);

        datePaint.setColor(COLOR_PRIMARY);
        datePaint.setTypeface(SANS_BOLD);
        datePaint.setTextAlign(Paint.Align.CENTER);

        tzTimePaint.setColor(COLOR_PRIMARY);
        tzTimePaint.setTypeface(SANS_BOLD);
        tzTimePaint.setTextAlign(Paint.Align.LEFT);

        tzLabelPaint.setColor(COLOR_MUTED);
        tzLabelPaint.setTypeface(SANS_NORMAL);
        tzLabelPaint.setTextAlign(Paint.Align.LEFT);

        dividerPaint.setColor(COLOR_DIVIDER);
        dividerPaint.setStyle(Paint.Style.STROKE);

        calTitlePaint.setColor(COLOR_PRIMARY);
        calTitlePaint.setTypeface(SANS_BOLD);
        calTitlePaint.setTextAlign(Paint.Align.CENTER);

        calHeaderPaint.setColor(COLOR_MUTED);
        calHeaderPaint.setTypeface(SANS_BOLD);
        calHeaderPaint.setTextAlign(Paint.Align.CENTER);

        calDayPaint.setColor(COLOR_PRIMARY);
        calDayPaint.setTypeface(SANS_BOLD);
        calDayPaint.setTextAlign(Paint.Align.CENTER);

        calTodayBgPaint.setColor(COLOR_PRIMARY);
        calTodayBgPaint.setStyle(Paint.Style.FILL);

        calTodayTextPaint.setColor(COLOR_BG);
        calTodayTextPaint.setTypeface(SANS_BOLD);
        calTodayTextPaint.setTextAlign(Paint.Align.CENTER);

        gearPaint.setColor(COLOR_GEAR);
        gearPaint.setStyle(Paint.Style.STROKE);
    }

    public void setOnSettingsClickListener(OnSettingsClickListener listener) {
        this.settingsListener = listener;
    }

    public void applyConfig(SettingsStore.Config newConfig) {
        if (newConfig == null) {
            return;
        }
        this.config = newConfig;
        this.cachedDayKey = -1; // force calendar rebuild if week start changed
        if (!newConfig.burnInShift) {
            burnInShiftX = 0;
            burnInShiftY = 0;
        }
        updateNow(System.currentTimeMillis());
    }

    public void updateNow(long epochMs) {
        TimeZone localTz = TimeZone.getDefault();

        ClockFormatter.formatTime(
                epochMs,
                localTz,
                scratchCal,
                config.main24Hour,
                config.showSeconds,
                false,
                scratchSb,
                scratchTime);
        mainTimeText = scratchTime.timeText;
        mainAmPmText = scratchTime.amPmText;

        dateHeaderText = ClockFormatter.formatDateHeader(epochMs, localTz, scratchCal, scratchSb);

        // Rebuild month grids only when local day or week-start setting changes.
        scratchCal.setTimeZone(localTz);
        scratchCal.setTimeInMillis(epochMs);
        int year = scratchCal.get(Calendar.YEAR);
        int month = scratchCal.get(Calendar.MONTH);
        int day = scratchCal.get(Calendar.DAY_OF_MONTH);
        int dayKey = (year * 400) + (month * 32) + day;
        if (dayKey != cachedDayKey || cachedWeekStartsOnMonday != config.weekStartsOnMonday) {
            cachedDayKey = dayKey;
            cachedWeekStartsOnMonday = config.weekStartsOnMonday;
            currentGrid = CalendarMonthBuilder.build(
                    year, month, day, config.weekStartsOnMonday, false);
            prevGrid = CalendarMonthBuilder.buildRelative(
                    year, month, -1, config.weekStartsOnMonday, true);
            nextGrid = CalendarMonthBuilder.buildRelative(
                    year, month, 1, config.weekStartsOnMonday, true);
        }

        // Format configured world time zones.
        List<TimeZoneEntry> zones = config.timeZones != null
                ? config.timeZones
                : Collections.<TimeZoneEntry>emptyList();
        int count = zones.size();
        if (tzTimes.length != count) {
            tzTimes = new String[count];
            tzLabels = new String[count];
        }
        for (int i = 0; i < count; i++) {
            TimeZoneEntry entry = zones.get(i);
            ClockFormatter.formatTime(
                    epochMs,
                    entry.getTimeZone(),
                    scratchCal,
                    config.world24Hour,
                    config.showSeconds,
                    true,
                    scratchSb,
                    scratchTime);
            tzTimes[i] = scratchTime.timeText;
            tzLabels[i] = ClockFormatter.formatZoneDisplayLabel(entry, epochMs, scratchDate);
        }

        // Optional subtle OLED burn-in shift (changes once per minute, +/-2px).
        if (config.burnInShift) {
            long minuteBucket = epochMs / 60000L;
            if (minuteBucket != lastShiftMinute) {
                lastShiftMinute = minuteBucket;
                int phase = (int) (minuteBucket % 8L);
                burnInShiftX = (phase % 3) - 1;
                burnInShiftY = ((phase / 3) % 3) - 1;
            }
        }

        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float minDim = Math.min(w, h);
        gearRadius = clamp(minDim * 0.022f, 9f * density, 16f * density);
        float margin = clamp(minDim * 0.03f, 12f * density, 24f * density);
        gearCenterX = w - margin - gearRadius;
        gearCenterY = margin + gearRadius;
        float hitHalf = Math.max(gearRadius * 2.4f, 26f * density);
        settingsHitRect.set(
                gearCenterX - hitHalf,
                gearCenterY - hitHalf,
                w,
                gearCenterY + hitHalf);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getAction();
        float x = event.getX();
        float y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            if (settingsHitRect.contains(x, y)) {
                gearPressed = true;
                invalidate();
                return true;
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            boolean inside = settingsHitRect.contains(x, y);
            if (inside != gearPressed) {
                gearPressed = inside;
                invalidate();
            }
            return gearPressed;
        } else if (action == MotionEvent.ACTION_UP) {
            boolean shouldTrigger = gearPressed && settingsHitRect.contains(x, y);
            if (gearPressed) {
                gearPressed = false;
                invalidate();
            }
            if (shouldTrigger && settingsListener != null) {
                settingsListener.onSettingsClicked();
                return true;
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            if (gearPressed) {
                gearPressed = false;
                invalidate();
            }
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        canvas.drawRect(0, 0, width, height, bgPaint);

        canvas.save();
        if (burnInShiftX != 0 || burnInShiftY != 0) {
            canvas.translate(burnInShiftX, burnInShiftY);
        }

        if (width >= height) {
            drawLandscape(canvas, width, height);
        } else {
            drawPortrait(canvas, width, height);
        }

        drawSettingsGear(canvas);
        canvas.restore();
    }

    private void drawLandscape(Canvas canvas, int width, int height) {
        float padX = width * 0.015f;
        float padY = height * 0.033f;
        float dividerX = width * 0.50f;
        float dividerStroke = Math.max(2f, height * 0.005f);
        dividerPaint.setStrokeWidth(dividerStroke);
        canvas.drawLine(dividerX, padY, dividerX, height - padY, dividerPaint);

        float leftX0 = padX;
        float leftX1 = dividerX - padX;
        float leftW = leftX1 - leftX0;
        float leftTop = padY;
        float leftBottom = height - padY;
        float leftH = leftBottom - leftTop;

        // Top group (clock + date) and bottom group (mini calendars) reserve space;
        // world timezones center in the remaining band between them.
        float topGroupBottom = drawClockAndDate(
                canvas, leftX0, leftW, leftTop, leftTop + leftH * 0.34f);

        float miniCalTop = leftBottom - leftH * 0.36f;
        drawMiniCalendarPair(canvas, leftX0, leftW, miniCalTop, leftBottom);

        drawWorldClocks(canvas, leftX0, leftW, topGroupBottom, miniCalTop);

        // Right pane: Current full month calendar
        float rightX0 = dividerX + padX * 1.4f;
        float rightX1 = width - padX;
        drawMainCalendar(canvas, rightX0, rightX1 - rightX0, padY, height - padY);
    }

    private void drawPortrait(Canvas canvas, int width, int height) {
        float padX = width * 0.04f;
        float padY = height * 0.025f;
        float contentW = width - 2f * padX;

        float topEnd = height * 0.37f;
        float clockBottom = drawClockAndDate(canvas, padX, contentW, padY, padY + height * 0.19f);
        drawWorldClocks(canvas, padX, contentW, clockBottom, topEnd - padY * 0.5f);

        dividerPaint.setStrokeWidth(Math.max(2f, width * 0.004f));
        canvas.drawLine(padX, topEnd, width - padX, topEnd, dividerPaint);

        float mainCalTop = topEnd + padY * 0.7f;
        float mainCalBottom = height * 0.76f;
        drawMainCalendar(canvas, padX, contentW, mainCalTop, mainCalBottom);

        float miniTop = mainCalBottom + padY * 0.6f;
        drawMiniCalendarPair(canvas, padX, contentW, miniTop, height - padY);
    }

    private float drawClockAndDate(
            Canvas canvas, float x0, float boxW, float top, float maxBottom) {
        float availH = maxBottom - top;
        float clockSize = availH * 0.54f;
        float amPmSize = clockSize * 0.31f;

        clockPaint.setTextSize(clockSize);
        amPmPaint.setTextSize(amPmSize);

        // Fit main clock + AM/PM horizontally even with wide fonts/narrow panes
        String sampleTime = config.showSeconds ? "12:59:59" : "12:59";
        float sampleW = clockPaint.measureText(sampleTime);
        float amPmGap = amPmTextLengthAwareGap(clockSize);
        float amPmW = mainAmPmText.length() > 0 ? amPmGap + amPmPaint.measureText("PM") : 0f;
        float maxClockRowW = boxW * 0.94f;
        if (sampleW + amPmW > maxClockRowW && (sampleW + amPmW) > 0f) {
            float scale = maxClockRowW / (sampleW + amPmW);
            clockSize *= scale;
            amPmSize *= scale;
            amPmGap *= scale;
            clockPaint.setTextSize(clockSize);
            amPmPaint.setTextSize(amPmSize);
        }

        float actualTimeW = clockPaint.measureText(mainTimeText);
        float actualAmPmW = mainAmPmText.length() > 0
                ? amPmGap + amPmPaint.measureText(mainAmPmText)
                : 0f;
        float totalRowW = actualTimeW + actualAmPmW;
        float startX = x0 + (boxW - totalRowW) * 0.5f;

        float clockTop = top + availH * 0.05f;
        float clockBaseline = clockTop - clockPaint.ascent();
        canvas.drawText(mainTimeText, startX, clockBaseline, clockPaint);

        if (mainAmPmText.length() > 0) {
            float clockMidY = clockBaseline + (clockPaint.ascent() + clockPaint.descent()) * 0.5f;
            float amPmBaseline = clockMidY - (amPmPaint.ascent() + amPmPaint.descent()) * 0.5f;
            canvas.drawText(mainAmPmText, startX + actualTimeW + amPmGap, amPmBaseline, amPmPaint);
        }

        float clockBottomY = clockBaseline + clockPaint.descent();

        // Date header below clock
        float dateSize = Math.min(availH * 0.19f, clockSize * 0.34f);
        datePaint.setTextSize(dateSize);
        float dateW = datePaint.measureText(dateHeaderText);
        if (dateW > boxW * 0.95f && dateW > 0f) {
            dateSize *= (boxW * 0.95f) / dateW;
            datePaint.setTextSize(dateSize);
        }
        float dateTop = clockBottomY + availH * 0.05f;
        float dateBaseline = dateTop - datePaint.ascent();
        canvas.drawText(dateHeaderText, x0 + boxW * 0.5f, dateBaseline, datePaint);

        return dateBaseline + datePaint.descent();
    }

    private float amPmTextLengthAwareGap(float clockSize) {
        return mainAmPmText.length() > 0 ? clockSize * 0.14f : 0f;
    }

    private void drawWorldClocks(
            Canvas canvas, float x0, float boxW, float bandTop, float bandBottom) {
        int count = tzTimes.length;
        if (count == 0) {
            return;
        }
        float bandH = bandBottom - bandTop;
        if (bandH <= 0f) {
            return;
        }

        float maxRowH = bandH / Math.max(count, 1);
        float timeSize = Math.min(bandH * 0.17f, maxRowH * 0.68f);
        timeSize = clamp(timeSize, 10f * density, 28f * density);
        float labelSize = timeSize * 0.72f;

        tzTimePaint.setTextSize(timeSize);
        tzLabelPaint.setTextSize(labelSize);

        float rowHeight = Math.min(maxRowH, timeSize * 1.45f);
        float totalRowsH = rowHeight * count;
        float startY = bandTop + (bandH - totalRowsH) * 0.5f;
        float centerX = x0 + boxW * 0.5f;

        for (int i = 0; i < count; i++) {
            String t = tzTimes[i];
            String l = tzLabels[i];

            float rowTimeSize = timeSize;
            float rowLabelSize = labelSize;
            tzTimePaint.setTextSize(rowTimeSize);
            tzLabelPaint.setTextSize(rowLabelSize);

            float gap = rowTimeSize * 0.45f;
            float tw = tzTimePaint.measureText(t);
            float lw = tzLabelPaint.measureText(l);
            float totalW = tw + gap + lw;

            if (totalW > boxW * 0.95f && totalW > 0f) {
                float scale = (boxW * 0.95f) / totalW;
                rowTimeSize *= scale;
                rowLabelSize *= scale;
                gap *= scale;
                tzTimePaint.setTextSize(rowTimeSize);
                tzLabelPaint.setTextSize(rowLabelSize);
                tw = tzTimePaint.measureText(t);
                lw = tzLabelPaint.measureText(l);
                totalW = tw + gap + lw;
            }

            float rowTop = startY + i * rowHeight;
            float rowMid = rowTop + rowHeight * 0.5f;
            float timeBaseline = rowMid - (tzTimePaint.ascent() + tzTimePaint.descent()) * 0.5f;
            float rowStartX = centerX - totalW * 0.5f;

            canvas.drawText(t, rowStartX, timeBaseline, tzTimePaint);
            canvas.drawText(l, rowStartX + tw + gap, timeBaseline, tzLabelPaint);
        }
    }

    private void drawMiniCalendarPair(
            Canvas canvas, float x0, float boxW, float top, float bottom) {
        float gap = boxW * 0.04f;
        float singleW = (boxW - gap) * 0.5f;
        if (prevGrid != null) {
            drawMonthGrid(canvas, prevGrid, x0, singleW, top, bottom, true);
        }
        if (nextGrid != null) {
            drawMonthGrid(canvas, nextGrid, x0 + singleW + gap, singleW, top, bottom, true);
        }
    }

    private void drawMainCalendar(
            Canvas canvas, float x0, float boxW, float top, float bottom) {
        if (currentGrid != null) {
            drawMonthGrid(canvas, currentGrid, x0, boxW, top, bottom, false);
        }
    }

    private void drawMonthGrid(
            Canvas canvas,
            CalendarMonthBuilder.MonthGrid grid,
            float x0,
            float boxW,
            float top,
            float bottom,
            boolean compact) {

        float boxH = bottom - top;
        if (boxW <= 0f || boxH <= 0f) {
            return;
        }

        float titleRatio = compact ? 0.16f : 0.11f;
        float headerRatio = compact ? 0.13f : 0.09f;

        float titleH = boxH * titleRatio;
        float headerH = boxH * headerRatio;
        float gridH = boxH - titleH - headerH;

        float titleSize = Math.min(titleH * 0.72f, boxW * (compact ? 0.11f : 0.082f));
        calTitlePaint.setTextSize(titleSize);
        float titleBaseline = (top + titleH * 0.5f)
                - (calTitlePaint.ascent() + calTitlePaint.descent()) * 0.5f;
        canvas.drawText(grid.title, x0 + boxW * 0.5f, titleBaseline, calTitlePaint);

        float colW = boxW / 7f;
        float headerTop = top + titleH;
        float headerSize = Math.min(headerH * 0.64f, colW * (compact ? 0.44f : 0.36f));
        calHeaderPaint.setTextSize(headerSize);
        float headerBaseline = (headerTop + headerH * 0.5f)
                - (calHeaderPaint.ascent() + calHeaderPaint.descent()) * 0.5f;

        for (int c = 0; c < 7; c++) {
            float cx = x0 + (c + 0.5f) * colW;
            canvas.drawText(grid.weekdayHeaders[c], cx, headerBaseline, calHeaderPaint);
        }

        int rows = Math.max(grid.rowCount, 1);
        float rowH = gridH / rows;
        float gridTop = headerTop + headerH;

        float daySize = Math.min(rowH * (compact ? 0.66f : 0.56f), colW * (compact ? 0.52f : 0.46f));
        calDayPaint.setTextSize(daySize);
        calTodayTextPaint.setTextSize(daySize);

        float cornerRadius = clamp(Math.min(colW, rowH) * 0.12f, 4f, 10f * density);

        for (int r = 0; r < rows; r++) {
            float cellTop = gridTop + r * rowH;
            float cellCenterY = cellTop + rowH * 0.5f;

            for (int c = 0; c < 7; c++) {
                int day = grid.cells[r][c];
                if (day <= 0) {
                    continue;
                }
                float cellLeft = x0 + c * colW;
                float cx = cellLeft + colW * 0.5f;
                String dayStr = Integer.toString(day);

                if (r == grid.highlightRow && c == grid.highlightCol) {
                    float insetX = colW * 0.08f;
                    float insetY = rowH * 0.08f;
                    todayRect.set(
                            cellLeft + insetX,
                            cellTop + insetY,
                            cellLeft + colW - insetX,
                            cellTop + rowH - insetY);
                    canvas.drawRoundRect(todayRect, cornerRadius, cornerRadius, calTodayBgPaint);
                    float baseline = cellCenterY
                            - (calTodayTextPaint.ascent() + calTodayTextPaint.descent()) * 0.5f;
                    canvas.drawText(dayStr, cx, baseline, calTodayTextPaint);
                } else {
                    float baseline = cellCenterY
                            - (calDayPaint.ascent() + calDayPaint.descent()) * 0.5f;
                    canvas.drawText(dayStr, cx, baseline, calDayPaint);
                }
            }
        }
    }

    private void drawSettingsGear(Canvas canvas) {
        if (gearRadius <= 0f) {
            return;
        }
        gearPaint.setColor(gearPressed ? COLOR_GEAR_PRESSED : COLOR_GEAR);
        float stroke = Math.max(1.8f, gearRadius * 0.22f);
        gearPaint.setStrokeWidth(stroke);

        float innerR = gearRadius * 0.36f;
        float ringR = gearRadius * 0.72f;
        canvas.drawCircle(gearCenterX, gearCenterY, innerR, gearPaint);
        canvas.drawCircle(gearCenterX, gearCenterY, ringR, gearPaint);

        for (int i = 0; i < 8; i++) {
            double angle = i * (Math.PI / 4.0);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float x1 = gearCenterX + cos * (ringR + stroke * 0.1f);
            float y1 = gearCenterY + sin * (ringR + stroke * 0.1f);
            float x2 = gearCenterX + cos * gearRadius;
            float y2 = gearCenterY + sin * gearRadius;
            canvas.drawLine(x1, y1, x2, y2, gearPaint);
        }
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }
}
