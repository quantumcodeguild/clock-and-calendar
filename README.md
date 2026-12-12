# Clock & Calendar

A lightweight, dependency-free, always-on Android desk clock and 3-month calendar app designed for **BlackBerry PlayBook** (via the Android 2.3.3 Gingerbread runtime and `apk2bar`) and **modern Android** devices.

Built to replace the browser + looping-video wake hack (`clock.html`) with a native app that stays awake cleanly, requires zero intervention after launch, and runs indefinitely without media decoder leaks or browser crashes.

## Features

- **Large High-Contrast Clock & Date**: Crisp white-on-black typography (12-hour AM/PM or 24-hour, optional seconds) and full uppercase date header.
- **Configurable World Time Zones**: Defaults to `UTC / GMT`, `LA (PST/PDT)`, and `INDIA (IST)`. Add, search, relabel, reorder, or remove up to 8 time zones from the Settings page.
- **3-Month Calendar View**: Large current-month grid with an inverted white pill highlighting today's date, plus previous-month and next-month mini calendars (Sunday-first or Monday-first).
- **Always-On Display**: Uses `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON`, `View.setKeepScreenOn`, and a screen wake lock. On the PlayBook's Gingerbread runtime it also extends the Android screen-off timeout; because the QNX backlight/standby timers sit outside Android, the companion `playbook-root` repo provides a `keep-awake` command that writes the QNX PPS display object directly. Can be disabled in Settings (enabled by default).
- **Responsive Layout**: Landscape 2-pane layout matching a 1024×600 desk display (PlayBook) and stacked portrait layout for phones/tablets.
- **Zero-Allocation Render Loop**: Custom `Canvas` view (`DashboardView`) with pre-allocated paints/buffers and wall-clock-aligned tick scheduling (`Handler.postDelayed`), plus listeners for system time/timezone changes.
- **Optional OLED Burn-In Protection**: Subtle periodic ±1 px pixel shift toggle in Settings for modern OLED screens.

## Opening Settings

Once launched, the app runs hands-free with no popups or distractions. To open Settings:
- Tap the subtle gear icon in the **top-right corner**, or
- Press the **Menu** key (or swipe down from the top bezel on BlackBerry PlayBook).

## Security & Open Source Design

- **Minimal Permissions**: Requests `WAKE_LOCK` to keep the display awake, plus `WRITE_SETTINGS` on the PlayBook build for the Gingerbread screen-timeout fallback. No `INTERNET`, storage, location, or other permissions.
- **Zero Network & Zero WebView**: Completely offline; avoids legacy Android 2.3.3 WebView vulnerabilities.
- **Zero Third-Party Dependencies**: Pure Java + standard Android API 1–10 framework classes only.
- **No Secrets**: Keystores are gitignored; `SettingsStore` uses `Context.MODE_PRIVATE` `SharedPreferences` and validates every time zone ID against `TimeZone.getAvailableIDs()`.
- **Non-Exported Internal Components**: `SettingsActivity` sets `android:exported="false"` and `android:allowBackup="false"`.

## Documentation

| Guide | What it covers |
| --- | --- |
| [docs/building.md](docs/building.md) | Unit tests, APK builds, and the PlayBook BAR |
| [docs/installing.md](docs/installing.md) | Install on a rooted PlayBook or modern Android |
| [docs/releasing.md](docs/releasing.md) | GitHub Actions releases, versioning, and signing secrets |
| [docs/README.md](docs/README.md) | Documentation index and quick reference |

Rooting and unsigned-BAR installation tooling lives in the companion
[`playbook-root`](https://github.com/quantumcodeguild/playbook-root) repository.

## Quick start

```bash
# Pure-Java unit tests (no Android SDK required)
./scripts/run-tests.sh

# Build APKs into build/outputs/
./scripts/build-apk.sh all

# Convert the PlayBook APK into an unsigned BAR
./scripts/build-bar.sh --build

# Install on modern Android
adb install build/outputs/clock-and-calendar-modern.apk
```

### BlackBerry PlayBook

BlackBerry's BAR signing and debug-token services have been shut down, so a
stock PlayBook can no longer install a freshly built BAR. Root the tablet from
Linux with the companion
[`playbook-root`](https://github.com/quantumcodeguild/playbook-root) repository,
then install the unsigned BAR:

```bash
./scripts/build-bar.sh --build
./scripts/deploy-bar.sh
```

Clone `playbook-root` next to this repository
(`git clone https://github.com/quantumcodeguild/playbook-root ../playbook-root`).
Both flashes erase the tablet and the root is tethered. For manual flashing,
run `../playbook-root/scripts/root-playbook.sh check-device` before each flash
to confirm the tablet is reachable in bootrom mode. Read the
[`playbook-root` README](https://github.com/quantumcodeguild/playbook-root#readme)
before you start.

## Attribution

Built with assistance from [OpenCode AI](https://opencode.ai) and [Google Antigravity](https://antigravity.google/).

## License

MIT — see [LICENSE](LICENSE).
