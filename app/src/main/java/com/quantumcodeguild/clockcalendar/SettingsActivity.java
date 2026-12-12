package com.quantumcodeguild.clockcalendar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Settings activity for configuring world time zones and clock/calendar preferences.
 * Built strictly with Android API 10 widgets so it works on PlayBook and modern Android.
 */
public final class SettingsActivity extends Activity {

    private static final int COLOR_BG = Color.rgb(18, 18, 18);
    private static final int COLOR_CARD = Color.rgb(34, 34, 34);
    private static final int COLOR_TEXT = Color.WHITE;
    private static final int COLOR_MUTED = Color.rgb(175, 175, 175);
    private static final int COLOR_BUTTON = Color.rgb(55, 55, 55);

    private SettingsStore settingsStore;
    private boolean main24Hour;
    private boolean world24Hour;
    private boolean showSeconds;
    private boolean weekStartsOnMonday;
    private boolean burnInShift;
    private boolean keepScreenOn;
    private final List<TimeZoneEntry> timeZones = new ArrayList<TimeZoneEntry>();

    private CheckBox cbMain24h;
    private CheckBox cbWorld24h;
    private CheckBox cbShowSeconds;
    private CheckBox cbMondayFirst;
    private CheckBox cbBurnInShift;
    private CheckBox cbKeepScreenOn;
    private LinearLayout zoneListContainer;

    private final Calendar scratchCal = new GregorianCalendar();
    private final Date scratchDate = new Date();
    private final StringBuilder scratchSb = new StringBuilder(16);
    private final ClockFormatter.FormattedTime scratchTime = new ClockFormatter.FormattedTime();
    private float density;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        density = getResources().getDisplayMetrics().density;
        settingsStore = new SettingsStore(this);
        loadFromStore();

        setContentView(buildRootView());
        refreshZoneList();
    }

    private void loadFromStore() {
        SettingsStore.Config cfg = settingsStore.load();
        main24Hour = cfg.main24Hour;
        world24Hour = cfg.world24Hour;
        showSeconds = cfg.showSeconds;
        weekStartsOnMonday = cfg.weekStartsOnMonday;
        burnInShift = cfg.burnInShift;
        keepScreenOn = cfg.keepScreenOn;
        timeZones.clear();
        timeZones.addAll(cfg.timeZones);
    }

    private void persistSettings() {
        settingsStore.save(new SettingsStore.Config(
                main24Hour,
                world24Hour,
                showSeconds,
                weekStartsOnMonday,
                burnInShift,
                keepScreenOn,
                timeZones));
    }

    private View buildRootView() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, pad, pad, pad);

        // Header bar with title and Done button
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(R.string.settings_title);
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);

        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, titleLp);

        Button doneBtn = createStyledButton(getString(R.string.btn_done), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        header.addView(doneBtn);
        root.addView(header);

        // Display Options section
        root.addView(createSectionHeader(getString(R.string.section_display)));

        cbMain24h = createOptionCheckBox(getString(R.string.pref_main_24h), main24Hour,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        main24Hour = isChecked;
                        persistSettings();
                    }
                });
        root.addView(cbMain24h);

        cbWorld24h = createOptionCheckBox(getString(R.string.pref_world_24h), world24Hour,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        world24Hour = isChecked;
                        persistSettings();
                        refreshZoneList();
                    }
                });
        root.addView(cbWorld24h);

        cbShowSeconds = createOptionCheckBox(getString(R.string.pref_show_seconds), showSeconds,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        showSeconds = isChecked;
                        persistSettings();
                        refreshZoneList();
                    }
                });
        root.addView(cbShowSeconds);

        cbMondayFirst = createOptionCheckBox(
                getString(R.string.pref_monday_first), weekStartsOnMonday,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        weekStartsOnMonday = isChecked;
                        persistSettings();
                    }
                });
        root.addView(cbMondayFirst);

        cbBurnInShift = createOptionCheckBox(getString(R.string.pref_burn_in_shift), burnInShift,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        burnInShift = isChecked;
                        persistSettings();
                    }
                });
        root.addView(cbBurnInShift);

        cbKeepScreenOn = createOptionCheckBox(
                getString(R.string.pref_keep_screen_on), keepScreenOn,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        keepScreenOn = isChecked;
                        persistSettings();
                    }
                });
        root.addView(cbKeepScreenOn);

        TextView keepScreenHint = new TextView(this);
        keepScreenHint.setText(R.string.hint_keep_screen_on);
        keepScreenHint.setTextColor(COLOR_MUTED);
        keepScreenHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        keepScreenHint.setPadding(dp(32), 0, 0, dp(4));
        root.addView(keepScreenHint);

        // World Time Zones section
        root.addView(createSectionHeader(getString(R.string.section_timezones)));

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(0, dp(4), 0, dp(10));

        Button addBtn = createStyledButton(getString(R.string.btn_add_timezone),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (timeZones.size() >= SettingsStore.MAX_TIME_ZONES) {
                            Toast.makeText(
                                    SettingsActivity.this,
                                    getString(R.string.msg_max_timezones, SettingsStore.MAX_TIME_ZONES),
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        showPickTimeZoneDialog();
                    }
                });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.rightMargin = dp(10);
        actionRow.addView(addBtn, addLp);

        Button resetBtn = createStyledButton(getString(R.string.btn_reset_defaults),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        timeZones.clear();
                        timeZones.addAll(TimeZoneEntry.createDefaults());
                        persistSettings();
                        refreshZoneList();
                    }
                });
        actionRow.addView(resetBtn);
        root.addView(actionRow);

        zoneListContainer = new LinearLayout(this);
        zoneListContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(zoneListContainer);

        TextView versionFooter = new TextView(this);
        versionFooter.setText(buildVersionText());
        versionFooter.setTextColor(COLOR_MUTED);
        versionFooter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        versionFooter.setGravity(Gravity.CENTER_HORIZONTAL);
        versionFooter.setPadding(0, dp(24), 0, dp(8));
        root.addView(versionFooter);

        scroll.addView(root);
        return scroll;
    }

    private TextView createSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(18), 0, dp(6));
        return tv;
    }

    private CheckBox createOptionCheckBox(
            String text,
            boolean checked,
            CompoundButton.OnCheckedChangeListener listener) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextColor(COLOR_TEXT);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        cb.setChecked(checked);
        cb.setMinimumHeight(dp(44));
        cb.setOnCheckedChangeListener(listener);
        return cb;
    }

    private Button createStyledButton(String label, View.OnClickListener listener) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextColor(COLOR_TEXT);
        btn.setBackgroundColor(COLOR_BUTTON);
        btn.setPadding(dp(14), dp(8), dp(14), dp(8));
        btn.setMinimumHeight(dp(42));
        btn.setOnClickListener(listener);
        return btn;
    }

    private String buildVersionText() {
        String versionName = "?";
        int versionCode = 0;
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (info.versionName != null && info.versionName.length() > 0) {
                versionName = info.versionName;
            }
            versionCode = info.versionCode;
        } catch (PackageManager.NameNotFoundException ignored) {
            // Fall back to the placeholder version label below.
        }
        return getString(R.string.version_label, versionName, versionCode);
    }

    private void refreshZoneList() {
        zoneListContainer.removeAllViews();
        if (timeZones.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.msg_no_timezones);
            empty.setTextColor(COLOR_MUTED);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            empty.setPadding(0, dp(8), 0, dp(8));
            zoneListContainer.addView(empty);
            return;
        }

        long now = System.currentTimeMillis();
        for (int i = 0; i < timeZones.size(); i++) {
            final int index = i;
            final TimeZoneEntry entry = timeZones.get(i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(COLOR_CARD);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = dp(8);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);

            ClockFormatter.formatTime(
                    now,
                    entry.getTimeZone(),
                    scratchCal,
                    world24Hour,
                    showSeconds,
                    true,
                    scratchSb,
                    scratchTime);
            String displayLabel = ClockFormatter.formatZoneDisplayLabel(entry, now, scratchDate);

            TextView primary = new TextView(this);
            primary.setText(scratchTime.timeText
                    + (scratchTime.amPmText.length() > 0 ? " " + scratchTime.amPmText : "")
                    + "   " + displayLabel);
            primary.setTextColor(COLOR_TEXT);
            primary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            primary.setTypeface(Typeface.DEFAULT_BOLD);
            textCol.addView(primary);

            TextView secondary = new TextView(this);
            secondary.setText(entry.getTimeZoneId()
                    + " (" + ClockFormatter.formatUtcOffset(entry.getTimeZone(), now) + ")");
            secondary.setTextColor(COLOR_MUTED);
            secondary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            textCol.addView(secondary);

            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(textCol, textLp);

            Button upBtn = createSmallActionButton("^", index > 0, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    moveZone(index, index - 1);
                }
            });
            row.addView(upBtn, smallBtnLayoutParams());

            Button downBtn = createSmallActionButton("v", index < timeZones.size() - 1,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            moveZone(index, index + 1);
                        }
                    });
            row.addView(downBtn, smallBtnLayoutParams());

            Button editBtn = createSmallActionButton(getString(R.string.btn_edit), true,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showEditEntryDialog(index, entry);
                        }
                    });
            row.addView(editBtn, smallBtnLayoutParams());

            Button removeBtn = createSmallActionButton("X", true, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    timeZones.remove(index);
                    persistSettings();
                    refreshZoneList();
                }
            });
            row.addView(removeBtn, smallBtnLayoutParams());

            zoneListContainer.addView(row, rowLp);
        }
    }

    private Button createSmallActionButton(
            String text, boolean enabled, View.OnClickListener listener) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setEnabled(enabled);
        btn.setTextColor(enabled ? COLOR_TEXT : COLOR_MUTED);
        btn.setBackgroundColor(COLOR_BUTTON);
        btn.setMinimumWidth(dp(40));
        btn.setMinimumHeight(dp(40));
        btn.setPadding(dp(8), dp(4), dp(8), dp(4));
        btn.setOnClickListener(listener);
        return btn;
    }

    private LinearLayout.LayoutParams smallBtnLayoutParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        return lp;
    }

    private void moveZone(int from, int to) {
        if (to < 0 || to >= timeZones.size()) {
            return;
        }
        TimeZoneEntry item = timeZones.remove(from);
        timeZones.add(to, item);
        persistSettings();
        refreshZoneList();
    }

    private void showPickTimeZoneDialog() {
        final String[] allIds = TimeZone.getAvailableIDs();
        Arrays.sort(allIds);
        final long now = System.currentTimeMillis();

        final List<String> filteredIds = new ArrayList<String>(allIds.length);
        final List<String> filteredDisplay = new ArrayList<String>(allIds.length);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(12), dp(8), dp(12), dp(8));

        final EditText searchBox = new EditText(this);
        searchBox.setHint(R.string.hint_search_timezone);
        searchBox.setSingleLine(true);
        container.addView(searchBox);

        final ListView listView = new ListView(this);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(280));
        container.addView(listView, listLp);

        final ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_list_item_1, filteredDisplay);
        listView.setAdapter(adapter);

        Runnable applyFilter = new Runnable() {
            @Override
            public void run() {
                String q = searchBox.getText().toString().trim().toLowerCase(Locale.US);
                filteredIds.clear();
                filteredDisplay.clear();
                for (int i = 0; i < allIds.length; i++) {
                    String id = allIds[i];
                    if (q.length() == 0 || id.toLowerCase(Locale.US).contains(q)) {
                        filteredIds.add(id);
                        String offset = ClockFormatter.formatUtcOffset(
                                TimeZone.getTimeZone(id), now);
                        filteredDisplay.add(id + " (" + offset + ")");
                    }
                }
                adapter.notifyDataSetChanged();
            }
        };
        applyFilter.run();

        final Runnable filterTask = applyFilter;
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterTask.run();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_select_timezone)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < filteredIds.size()) {
                    String pickedId = filteredIds.get(position);
                    dialog.dismiss();
                    showEditEntryDialog(-1, new TimeZoneEntry(
                            pickedId,
                            TimeZoneEntry.defaultLabelForId(pickedId),
                            !("UTC".equals(pickedId) || "GMT".equals(pickedId))));
                }
            }
        });

        dialog.show();
    }

    private void showEditEntryDialog(final int existingIndex, final TimeZoneEntry seed) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(16), dp(10), dp(16), dp(6));

        TextView idLabel = new TextView(this);
        idLabel.setText(seed.getTimeZoneId());
        idLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        container.addView(idLabel);

        final EditText labelInput = new EditText(this);
        labelInput.setHint(R.string.hint_zone_label);
        labelInput.setText(seed.getLabel());
        labelInput.setSingleLine(true);
        container.addView(labelInput);

        final CheckBox abbrevCheck = new CheckBox(this);
        abbrevCheck.setText(R.string.pref_show_zone_abbrev);
        abbrevCheck.setChecked(seed.isShowAbbrev());
        container.addView(abbrevCheck);

        new AlertDialog.Builder(this)
                .setTitle(existingIndex >= 0
                        ? R.string.dialog_edit_timezone
                        : R.string.dialog_configure_timezone)
                .setView(container)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        TimeZoneEntry updated = new TimeZoneEntry(
                                seed.getTimeZoneId(),
                                labelInput.getText().toString(),
                                abbrevCheck.isChecked());
                        if (existingIndex >= 0) {
                            timeZones.set(existingIndex, updated);
                        } else {
                            timeZones.add(updated);
                        }
                        persistSettings();
                        refreshZoneList();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * density);
    }
}
