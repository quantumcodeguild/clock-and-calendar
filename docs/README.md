# Documentation

Detailed guides for building and installing Clock & Calendar. The
[main README](../README.md) covers the app itself; these files cover the
toolchain.

| Guide | What it covers |
| --- | --- |
| [Building](building.md) | Unit tests, APK builds, and the PlayBook BAR |
| [Installing the app](installing.md) | Install on a rooted PlayBook or modern Android |
| [Releasing](releasing.md) | GitHub Actions releases, versioning, and signing secrets |

PlayBook rooting and unsigned-BAR installation live in the companion
[`playbook-root`](https://github.com/quantumcodeguild/playbook-root) repository.

> **Retired BlackBerry services:** BlackBerry's BAR signing and debug-token
> services have been shut down. Signed BARs and new debug tokens can no longer
> be created, so rooting the PlayBook is the only way to install a freshly built
> BAR.

## Quick reference

| Script | Purpose |
| --- | --- |
| `scripts/run-tests.sh` | Pure-Java unit tests (no Android SDK required) |
| `scripts/build-apk.sh` | Build signed, unsigned, or both PlayBook and modern APKs |
| `scripts/build-bar.sh` | Convert the PlayBook APK into an unsigned BAR (signed or unsigned source APK) |
| `scripts/deploy-bar.sh` | Install a BAR over USB or Wi-Fi (default `169.254.0.1`), falling back to `appInstaller.cgi` when `blackberry-deploy` fails |

## Typical paths

**Modern Android:** build the APK, then `adb install`.

```bash
./scripts/build-apk.sh modern
adb install build/outputs/clock-and-calendar-modern.apk
```

**BlackBerry PlayBook:** root the tablet with
[`playbook-root`](https://github.com/quantumcodeguild/playbook-root), then
install the unsigned BAR.

```bash
./scripts/build-bar.sh --build
./scripts/deploy-bar.sh
```

See the
[`playbook-root` README](https://github.com/quantumcodeguild/playbook-root#readme)
for the destructive-flash warnings and the full rooting procedure.
