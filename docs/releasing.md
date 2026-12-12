# Releasing

Releases are produced by GitHub Actions. Version numbers live in
[`gradle.properties`](../gradle.properties) and follow SemVer 2.0.0. The
workflows use the same [`scripts/build-apk.sh`](../scripts/build-apk.sh) and
[`scripts/build-bar.sh`](../scripts/build-bar.sh) as local builds.

## Pull requests

The **PR Build & SemVer Check** workflow:

1. Requires a Conventional Commits-style PR title, for example
   `fix: keep the PlayBook display awake`.
2. Requires exactly one SemVer label:
   - `semver:major`
   - `semver:minor`
   - `semver:patch`
   - `semver:prerelease`
   - `semver:none`
3. Computes the version this PR would release, then appends a temporary
   `-pr.<short-sha>` suffix. For example, a `semver:patch` PR on `1.0.0`
   becomes `1.0.1-pr.abc1234`. Nothing is committed to the PR branch.
4. Runs the unit tests, builds **unsigned** PlayBook and modern APKs, and
   converts the unsigned PlayBook APK into an **unsigned BAR**.
5. Uploads the unsigned APKs and BAR as a workflow artifact for the developer
   to download.

Fork PRs are checked and built the same way but cannot be modified.

## Merges to `main`

The **Build & Release** workflow runs when app, build, script, or workflow files
change. It:

1. Reads the merged PR's SemVer label from the GitHub API (falling back to the
   commit message when there is no PR).
2. Computes and applies the next `appVersion` / `appVersionCode` in
   `gradle.properties`, then commits the bump back to `main` with `[skip ci]`.
   The bump is idempotent: if `gradle.properties` is already ahead of the latest
   release tag, it is not bumped twice.
3. Runs the unit tests and builds both **unsigned** and **signed** PlayBook and
   modern APKs.
4. Builds an **unsigned BAR** from the signed PlayBook APK (`apk2bar` requires a
   signed source APK; the BAR itself is not signed).
5. Publishes a GitHub Release tagged `v<appVersion>` containing:
   - `clock-and-calendar-playbook-<version>-signed.apk`
   - `clock-and-calendar-modern-<version>-signed.apk`
   - `clock-and-calendar-playbook-<version>-unsigned.apk`
   - `clock-and-calendar-modern-<version>-unsigned.apk`
   - `clock-and-calendar-playbook-<version>.bar`
   - `SHA256SUMS.txt`

If a release for the computed version already exists, the workflow skips
releasing again. You can also run the workflow manually from the Actions tab;
manual runs build and release the current version without bumping it.

> **Branch protection:** the bump commit is pushed with the workflow's
> `GITHUB_TOKEN`. If `main` rejects bot pushes, the release still builds with
> the computed version, but `gradle.properties` will not be updated. Allow the
> Actions bot to push (or use a PAT) if you want the bump persisted.

## Required signing secrets

Configure these repository secrets before merging to `main`. Without them the
release job fails rather than publishing an APK signed with a throwaway key.

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded release keystore |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias inside the keystore |
| `KEY_PASSWORD` | Password for the key alias |

Create a keystore if you do not already have one:

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias clockcalendar \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Clock & Calendar, O=Quantum Code Guild, C=US"
```

Encode it and add the secrets with the GitHub CLI:

```bash
base64 -w0 release.keystore | gh secret set KEYSTORE_BASE64
gh secret set KEYSTORE_PASSWORD
gh secret set KEY_ALIAS
gh secret set KEY_PASSWORD
```

On macOS, use `base64 -i release.keystore` instead of `base64 -w0`.

Keep `release.keystore` and its passwords out of Git. `.gitignore` already
excludes `*.keystore` and `*.jks`. Losing the keystore means future releases
cannot be installed as updates over existing installations.

## Building the same APKs locally

The release workflow uses the same scripts as local builds:

```bash
KEYSTORE_PATH=/path/to/release.keystore \
KEYSTORE_PASS='...' \
KEY_ALIAS='clockcalendar' \
KEY_PASS='...' \
./scripts/build-apk.sh all --both

./scripts/build-bar.sh
```

Outputs go to `build/outputs/`. Pass `--unsigned` to `build-apk.sh` for an
unsigned-only build, and `--unsigned` to `build-bar.sh` to convert the unsigned
PlayBook APK (the script signs a temporary copy for `apk2bar`; the BAR output
remains unsigned).
