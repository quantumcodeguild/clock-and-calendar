# Installing the app

## Modern Android

```bash
./scripts/build-apk.sh modern
adb install build/outputs/clock-and-calendar-modern.apk
```

## BlackBerry PlayBook

These steps work on a rooted PlayBook. A stock tablet cannot install a freshly
built BAR; root it first with the companion
[`playbook-root`](https://github.com/quantumcodeguild/playbook-root) repository.

### Installing with deploy-bar.sh

1. Build the BAR package:
   ```bash
   ./scripts/build-bar.sh --build
   ```
2. Enable **Development Mode** on your PlayBook (*Settings → Security → Development Mode*)
   and set the device password. The default USB address is `169.254.0.1`; if
   you use Wi-Fi, note the PlayBook's IP address instead.
3. Install the BAR:
   ```bash
   # Development Mode over USB uses the default address
   ./scripts/deploy-bar.sh

   # Over Wi-Fi, pass the tablet's address
   ./scripts/deploy-bar.sh --device <playbook-ip>
   ```

   The script prompts for the PlayBook password. You can also pass it directly,
   or use environment variables:

   ```bash
   PLAYBOOK_DEVICE=192.168.1.42 \
   PLAYBOOK_PASSWORD='...' \
   ./scripts/deploy-bar.sh
   ```

   `PLAYBOOK_DEVICE` also defaults to `169.254.0.1`.

`deploy-bar.sh` uses the `blackberry-deploy` tool downloaded by
`build-bar.sh`, installs the app, and launches it. Use `--no-launch` to skip
launching, or `--bar <file>` to deploy a different BAR.

On a rooted PlayBook, `blackberry-deploy` often fails with
`peer not authenticated` because it cannot negotiate the tablet's legacy TLS.
The script detects that error and automatically retries through the Development
Mode web installer (`appInstaller.cgi`) using the helper from a sibling
`playbook-root` checkout. The fallback needs the downloaded Psyden scripts:

```bash
../playbook-root/scripts/root-playbook.sh download
```

### Installing directly through appInstaller.cgi

To skip `blackberry-deploy` entirely, use the web installer in the
`playbook-root` repository:

```bash
../playbook-root/scripts/root-playbook.sh install \
  --bar build/outputs/clock-and-calendar-playbook.bar \
  --device-password '<password>'
```

The install goes through `playbook-root/scripts/install-bar.py`, which talks to
`appInstaller.cgi` with the legacy TLS settings the PlayBook needs. The tablet
may show a password prompt that must be accepted.

### Other PlayBook installers

DDPB and PlayBook App Manager can also install unsigned BARs on a rooted tablet.
They are GUI alternatives to `root-playbook.sh install`.

### Keeping the PlayBook screen awake

The app requests a wake lock and extends the Android screen-off timeout, but the
PlayBook's backlight and standby timers are controlled by QNX, outside the
Android runtime. After the tablet is rooted and SSH works, run the companion
helper once per boot:

```bash
../playbook-root/scripts/root-playbook.sh keep-awake
```

It disables automatic dimming and raises the battery/charger backlight and
standby timeouts to the maximum accepted by `power_brain`. Undo it with
`restore-display`. See the
[`playbook-root` README](https://github.com/quantumcodeguild/playbook-root#keeping-the-screen-awake)
for details and the tethered-root caveat.

## Opening the app

Once launched, the app runs hands-free. To reach Settings, tap the gear icon in
the top-right corner or press the Menu key (swipe down from the top bezel on a
PlayBook).
