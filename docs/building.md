# Building

## 1. Run pure-Java unit tests (no Android SDK required)

```bash
./scripts/run-tests.sh
```

## 2. Build APKs (zero-Gradle scripts)

Requires a JDK (`javac`, `keytool`) and an Android SDK with `build-tools` plus at
least one `platforms/android-*` containing `android.jar`.

Version name and version code come from [`gradle.properties`](../gradle.properties):

```properties
appVersion=1.0.0
appVersionCode=1
```

```bash
./scripts/build-apk.sh all
```

By default this produces **signed** APKs using `build/debug.keystore` (created
on first use and gitignored). Select what to emit with:

```bash
./scripts/build-apk.sh all --signed     # signed only (default)
./scripts/build-apk.sh all --unsigned   # unsigned only
./scripts/build-apk.sh all --both       # signed and unsigned
```

Outputs in `build/outputs/`:

- `clock-and-calendar-playbook.apk` — `minSdkVersion=10`, `targetSdkVersion=10`,
  signed with APK Signature Scheme **v1 only** for `apk2bar` compatibility.
- `clock-and-calendar-modern.apk` — `minSdkVersion=10`, `targetSdkVersion=34`,
  signed with v1+v2+v3 for modern Android devices (Android 14+ friendly).
- `clock-and-calendar-playbook-unsigned.apk` — unsigned PlayBook APK (with `--unsigned`/`--both`).
- `clock-and-calendar-modern-unsigned.apk` — unsigned modern APK (with `--unsigned`/`--both`).

Build one target at a time with `./scripts/build-apk.sh playbook` or
`./scripts/build-apk.sh modern`.

For CI-style test builds, append a temporary suffix without editing
`gradle.properties`:

```bash
./scripts/build-apk.sh all --unsigned --version-suffix "-pr.abc1234"
# or override completely:
APP_VERSION_OVERRIDE=1.0.1-pr.abc1234 APP_VERSION_CODE_OVERRIDE=2 \
  ./scripts/build-apk.sh all --unsigned
```

For release builds, supply your own keystore outside git:

```bash
KEYSTORE_PATH=/path/to/release.keystore \
KEYSTORE_PASS=... KEY_ALIAS=... KEY_PASS=... \
./scripts/build-apk.sh all --both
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

To convert the unsigned PlayBook APK instead:

```bash
./scripts/build-bar.sh --unsigned
```

`apk2bar` rejects unsigned APKs, so `build-bar.sh` signs a temporary copy
before conversion. The resulting BAR is still unsigned.

Output: `build/outputs/clock-and-calendar-playbook.bar` (or
`clock-and-calendar-playbook-unsigned.bar` with `--unsigned`).

The BAR is unsigned; install it on a PlayBook rooted with the companion
[`playbook-root`](https://github.com/quantumcodeguild/playbook-root) repository.
