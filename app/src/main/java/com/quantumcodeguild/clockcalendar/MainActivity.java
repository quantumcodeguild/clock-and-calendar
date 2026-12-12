package com.quantumcodeguild.clockcalendar;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/**
 * Fullscreen always-on desk clock and calendar activity.
 * Requires zero user intervention once launched and keeps the display awake
 * with both FLAG_KEEP_SCREEN_ON and a screen wake lock for the PlayBook runtime.
 */
public final class MainActivity extends Activity implements DashboardView.OnSettingsClickListener {

    private static final int MENU_SETTINGS = 1;
    private static final String WAKE_LOCK_TAG = "ClockCalendar:screen";
    private static final int SCREEN_OFF_TIMEOUT_NEVER = Integer.MAX_VALUE;

    private DashboardView dashboardView;
    private SettingsStore settingsStore;
    private SettingsStore.Config currentConfig;
    private PowerManager.WakeLock screenWakeLock;
    private int previousScreenOffTimeout = -1;
    private boolean screenOffTimeoutApplied = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running = false;
    private boolean receiverRegistered = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }
            long now = System.currentTimeMillis();
            dashboardView.updateNow(now);
            scheduleNextTick(now);
        }
    };

    private final BroadcastReceiver timeChangeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (running && dashboardView != null) {
                long now = System.currentTimeMillis();
                dashboardView.updateNow(now);
                scheduleNextTick(now);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        settingsStore = new SettingsStore(this);
        dashboardView = new DashboardView(this);
        dashboardView.setOnSettingsClickListener(this);
        setContentView(dashboardView);

        applyImmersiveModeIfSupported();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveModeIfSupported();

        currentConfig = settingsStore.load();
        dashboardView.applyConfig(currentConfig);
        applyKeepScreenOn(currentConfig.keepScreenOn);

        running = true;
        registerTimeReceiver();

        long now = System.currentTimeMillis();
        dashboardView.updateNow(now);
        scheduleNextTick(now);
    }

    @Override
    protected void onPause() {
        running = false;
        handler.removeCallbacks(tickRunnable);
        unregisterTimeReceiver();
        releaseScreenWakeLock();
        restoreSystemScreenOffTimeout();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveModeIfSupported();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(Menu.NONE, MENU_SETTINGS, Menu.NONE, R.string.menu_settings);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MENU_SETTINGS) {
            openSettings();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            openSettings();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onSettingsClicked() {
        openSettings();
    }

    private void openSettings() {
        Intent intent = new Intent(this, SettingsActivity.class);
        startActivity(intent);
    }

    private void scheduleNextTick(long nowMs) {
        handler.removeCallbacks(tickRunnable);
        if (!running) {
            return;
        }
        long stepMs = (currentConfig != null && !currentConfig.showSeconds) ? 60000L : 1000L;
        long delayMs = stepMs - (nowMs % stepMs);
        if (delayMs < 50L) {
            delayMs += stepMs;
        }
        handler.postDelayed(tickRunnable, delayMs);
    }

    private void registerTimeReceiver() {
        if (receiverRegistered) {
            return;
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        registerReceiver(timeChangeReceiver, filter);
        receiverRegistered = true;
    }

    private void unregisterTimeReceiver() {
        if (!receiverRegistered) {
            return;
        }
        try {
            unregisterReceiver(timeChangeReceiver);
        } catch (IllegalArgumentException ignored) {
            // Receiver was already unregistered by the system.
        }
        receiverRegistered = false;
    }

    private void applyKeepScreenOn(boolean keepScreenOn) {
        if (keepScreenOn) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if (dashboardView != null) {
                dashboardView.setKeepScreenOn(true);
            }
            acquireScreenWakeLock();
            applySystemScreenOffTimeout();
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if (dashboardView != null) {
                dashboardView.setKeepScreenOn(false);
            }
            releaseScreenWakeLock();
            restoreSystemScreenOffTimeout();
        }
    }

    private void acquireScreenWakeLock() {
        if (screenWakeLock == null) {
            PowerManager powerManager =
                    (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (powerManager == null) {
                return;
            }
            screenWakeLock = powerManager.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK, WAKE_LOCK_TAG);
            screenWakeLock.setReferenceCounted(false);
        }
        if (!screenWakeLock.isHeld()) {
            try {
                screenWakeLock.acquire();
            } catch (RuntimeException ignored) {
                // Some runtimes reject legacy wake locks; the window flag still applies.
                screenWakeLock = null;
            }
        }
    }

    private void releaseScreenWakeLock() {
        if (screenWakeLock != null && screenWakeLock.isHeld()) {
            try {
                screenWakeLock.release();
            } catch (RuntimeException ignored) {
                // Already released by the system.
            }
        }
    }

    /**
     * Best-effort fallback for the PlayBook's Gingerbread runtime, where the
     * QNX display timer is not covered by Android window flags or wake locks.
     * Only applied on API 10; modern devices keep their own timeout setting.
     */
    private void applySystemScreenOffTimeout() {
        if (Build.VERSION.SDK_INT > 10) {
            return;
        }
        try {
            if (!screenOffTimeoutApplied) {
                previousScreenOffTimeout = Settings.System.getInt(
                        getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT,
                        -1);
            }
            Settings.System.putInt(
                    getContentResolver(),
                    Settings.System.SCREEN_OFF_TIMEOUT,
                    SCREEN_OFF_TIMEOUT_NEVER);
            screenOffTimeoutApplied = true;
        } catch (RuntimeException ignored) {
            // WRITE_SETTINGS may be unavailable; the window flag still applies.
        }
    }

    private void restoreSystemScreenOffTimeout() {
        if (!screenOffTimeoutApplied) {
            return;
        }
        try {
            if (previousScreenOffTimeout >= 0) {
                Settings.System.putInt(
                        getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT,
                        previousScreenOffTimeout);
            }
            screenOffTimeoutApplied = false;
            previousScreenOffTimeout = -1;
        } catch (RuntimeException ignored) {
            // Keep the saved value so a later pause/resume can retry.
        }
    }

    private void applyImmersiveModeIfSupported() {
        // SYSTEM_UI_FLAG_IMMERSIVE_STICKY was introduced in API 19 (KitKat).
        // Using literal bitflags keeps this compatible with API 10 PlayBook builds.
        if (Build.VERSION.SDK_INT >= 19) {
            final int flags = 0x00001000   // View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | 0x00000002           // View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | 0x00000004           // View.SYSTEM_UI_FLAG_FULLSCREEN
                    | 0x00000400           // View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | 0x00000200           // View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | 0x00000100;          // View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } else {
            View decor = getWindow().getDecorView();
            decor.setVisibility(View.VISIBLE);
        }
    }
}
