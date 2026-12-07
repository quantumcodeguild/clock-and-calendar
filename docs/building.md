# Building

## 1. Run pure-Java unit tests (no Android SDK required)

```bash
./scripts/run-tests.sh
```

## 2. Build APKs (zero-Gradle scripts)

Requires a JDK (`javac`, `keytool`) and an Android SDK with `build-tools` plus at
least one `platforms/android-*` containing `android.jar`.

```bash
./scripts/build-apk.sh all
```

Outputs in `build/outputs/`:

- `clock-and-calendar-playbook.apk` — `minSdkVersion=10`, `targetSdkVersion=10`,
  signed with APK Signature Scheme **v1 only** for `apk2bar` compatibility.
- `clock-and-calendar-modern.apk` — `minSdkVersion=10`, `targetSdkVersion=34`,
  signed with v1+v2+v3 for modern Android devices (Android 14+ friendly).

Build one target at a time with `./scripts/build-apk.sh playbook` or
`./scripts/build-apk.sh modern`.

For release builds, supply your own keystore outside git:

```bash
KEYSTORE_PATH=/path/to/release.keystore \
KEYSTORE_PASS=... KEY_ALIAS=... KEY_PASS=... \
./scripts/build-apk.sh all
```

## 3. Build the PlayBook BAR

BlackBerry's `apk2bar` command-line tools are no longer distributed, so
`build-bar.sh` downloads the archived official `CommandLineTools` bundle once
into `build/tools/` (gitignored). If you already have the BlackBerry tools
installed, point `BB_TOOLS_DIR` at the directory containing `bin/apk2bar`.

```bash
./scripts/build-bar.sh --build
```

`--build` runs `scripts/build-apk.sh playbook` first; omit it to convert the
existing `build/outputs/clock-and-calendar-playbook.apk`.

Output: `build/outputs/clock-and-calendar-playbook.bar`

The BAR is unsigned; install it on a PlayBook rooted with the companion
[`playbook-root`](https://github.com/quantumcodeguild/playbook-root) repository.
