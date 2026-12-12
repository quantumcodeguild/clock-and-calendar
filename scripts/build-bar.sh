#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="${ROOT_DIR}/build/outputs"
WORK_DIR="${ROOT_DIR}/build/bar"
DEFAULT_APK="${OUT_DIR}/clock-and-calendar-playbook.apk"

# BlackBerry's original APK->BAR conversion tools are no longer distributed.
# The script uses a local installation when available (BB_TOOLS_DIR) and
# otherwise downloads the archived official CommandLineTools bundle once into
# build/tools/ (which is gitignored).
BB_TOOLS_URL="${BB_TOOLS_URL:-https://web.archive.org/web/20120709010620id_/https://bdsc.webapps.blackberry.com/android/downloads/fetch/CommandLineTools.zip}"
BB_TOOLS_SHA256="${BB_TOOLS_SHA256:-091ad42f30af91b3b683ccff60858d499a24184f07e07f12e5b2aca91ed8d5c3}"
BB_TOOLS_DIR="${BB_TOOLS_DIR:-}"

PACKAGE_AUTHOR="${BB_PACKAGE_AUTHOR:-Quantum Code Guild}"

APK_PATH="${DEFAULT_APK}"
UNSIGNED_APK="${OUT_DIR}/clock-and-calendar-playbook-unsigned.apk"
BUILD_APK=0

usage() {
    cat <<'EOF'
Usage: ./scripts/build-bar.sh [options]

Convert build/outputs/clock-and-calendar-playbook.apk into a BlackBerry
PlayBook .bar package using BlackBerry's apk2bar tool.

The resulting BAR is unsigned. It installs on a rooted PlayBook; this script
does not sign.

Options:
  --apk <file>   Convert a specific APK (default: build/outputs/clock-and-calendar-playbook.apk)
  --unsigned     Convert build/outputs/clock-and-calendar-playbook-unsigned.apk
  --build        Build the PlayBook APK first via scripts/build-apk.sh
  -h, --help     Show this help

Environment:
  BB_TOOLS_DIR        Existing blackberry.tools.SDK directory (contains bin/apk2bar)
  BB_TOOLS_URL        Override the archived CommandLineTools.zip download URL
  BB_TOOLS_SHA256     SHA-256 for BB_TOOLS_URL (empty disables verification)
  BB_PACKAGE_AUTHOR   Package-Author written into the BAR manifest
  ANDROID_SDK_ROOT    Android SDK root (otherwise ANDROID_HOME, ~/Android/Sdk, /usr/lib/android-sdk)

Output:
  build/outputs/<apk-name>.bar
EOF
}

log() {
    printf '==> %s\n' "$*"
}

warn() {
    printf 'WARNING: %s\n' "$*" >&2
}

die() {
    printf 'ERROR: %s\n' "$*" >&2
    exit 1
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --apk)
            [[ $# -ge 2 ]] || die "--apk requires a file path"
            APK_PATH="$2"
            shift 2
            ;;
        --unsigned)
            APK_PATH="${UNSIGNED_APK}"
            shift
            ;;
        --build)
            BUILD_APK=1
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            die "Unknown option: $1 (use --help)"
            ;;
    esac
done

command -v java >/dev/null 2>&1 || die "java is required."

# --- Android SDK (apk2bar expects <sdk>/platform-tools/aapt, even though modern
# --- SDKs keep aapt under build-tools). ---------------------------------------
find_aapt() {
    local sdk candidate
    for sdk in "${ANDROID_SDK_ROOT:-}" "${ANDROID_HOME:-}" "${HOME}/Android/Sdk" "/usr/lib/android-sdk"; do
        [[ -n "${sdk}" && -d "${sdk}/build-tools" ]] || continue
        candidate="$(find "${sdk}/build-tools" -mindepth 2 -maxdepth 2 -type f -name aapt -perm -u+x | sort -V | tail -n 1 || true)"
        if [[ -n "${candidate}" ]]; then
            printf '%s\n' "${candidate}"
            return 0
        fi
    done
    return 1
}

AAPT="$(find_aapt || true)"
if [[ -z "${AAPT}" ]]; then
    die "No Android build-tools aapt found. Set ANDROID_SDK_ROOT/ANDROID_HOME or install build-tools."
fi
AAPT="$(readlink -f "${AAPT}")"

SDK_SHIM="${ROOT_DIR}/build/bb-sdk"
rm -rf "${SDK_SHIM}"
mkdir -p "${SDK_SHIM}/platform-tools"
ln -s "${AAPT}" "${SDK_SHIM}/platform-tools/aapt"

# --- Locate (or fetch) BlackBerry command-line tools. --------------------------
find_bb_tools() {
    local candidate
    for candidate in \
        "${BB_TOOLS_DIR}" \
        "${ROOT_DIR}/build/tools/blackberry.tools.SDK" \
        "${HOME}/blackberry.tools.SDK" \
        "/opt/blackberry.tools.SDK"; do
        [[ -n "${candidate}" && -f "${candidate}/bin/apk2bar" ]] || continue
        printf '%s\n' "${candidate}"
        return 0
    done
    return 1
}

install_bb_tools() {
    local tools_root="${ROOT_DIR}/build/tools"
    local archive="${tools_root}/CommandLineTools.zip"
    local partial="${archive}.part"

    command -v curl >/dev/null 2>&1 || die "curl is required to download the BlackBerry tools."
    command -v unzip >/dev/null 2>&1 || die "unzip is required to extract the BlackBerry tools."

    mkdir -p "${tools_root}"
    if [[ ! -f "${archive}" ]]; then
        log "Downloading BlackBerry command-line tools (one time, cached in build/tools)" >&2
        if ! curl -fL --retry 3 --connect-timeout 30 -o "${partial}" "${BB_TOOLS_URL}"; then
            rm -f "${partial}"
            die "Could not download the BlackBerry tools. Set BB_TOOLS_DIR to an existing blackberry.tools.SDK directory."
        fi
        if [[ -n "${BB_TOOLS_SHA256}" ]]; then
            if ! printf '%s  %s\n' "${BB_TOOLS_SHA256}" "${partial}" | sha256sum -c - >&2; then
                rm -f "${partial}"
                die "BlackBerry tools archive checksum mismatch."
            fi
        fi
        mv "${partial}" "${archive}"
    fi

    rm -rf "${tools_root}/blackberry.tools.SDK"
    unzip -q "${archive}" -d "${tools_root}"
    chmod +x "${tools_root}"/blackberry.tools.SDK/bin/* 2>/dev/null || true
}

BB_TOOLS="$(find_bb_tools || true)"
if [[ -z "${BB_TOOLS}" ]]; then
    install_bb_tools
    BB_TOOLS="${ROOT_DIR}/build/tools/blackberry.tools.SDK"
fi
[[ -f "${BB_TOOLS}/bin/apk2bar" ]] || die "apk2bar not found in ${BB_TOOLS}/bin"

# --- Build/validate the APK. -------------------------------------------------
if [[ "${BUILD_APK}" -eq 1 || ! -f "${APK_PATH}" ]]; then
    log "Building PlayBook APK"
    if [[ "${APK_PATH}" == *-unsigned.apk ]]; then
        "${ROOT_DIR}/scripts/build-apk.sh" playbook --unsigned
    else
        "${ROOT_DIR}/scripts/build-apk.sh" playbook
    fi
fi
[[ -f "${APK_PATH}" ]] || die "APK not found: ${APK_PATH}"

BAR_BASENAME="$(basename "${APK_PATH}" .apk).bar"

# --- Convert APK -> unsigned BAR. --------------------------------------------
rm -rf "${WORK_DIR}"
mkdir -p "${WORK_DIR}"

# apk2bar requires the source APK to carry a v1 JAR signature. If the caller
# passed an unsigned APK, sign a temporary copy for conversion only. The BAR
# that apk2bar writes is still unsigned.
apk_has_v1_signature() {
    command -v unzip >/dev/null 2>&1 || return 1
    unzip -l "$1" 2>/dev/null | grep -q 'META-INF/.*\.SF'
}

if ! apk_has_v1_signature "${APK_PATH}"; then
    log "Input APK is unsigned; signing a temporary copy for apk2bar (BAR output remains unsigned)"
    BUILD_TOOLS_DIR="$(dirname "${AAPT}")"
    APKSIGNER="${BUILD_TOOLS_DIR}/apksigner"
    [[ -x "${APKSIGNER}" ]] || die "apksigner not found next to aapt (${BUILD_TOOLS_DIR})."

    KEYSTORE_PATH="${KEYSTORE_PATH:-${ROOT_DIR}/build/debug.keystore}"
    KEYSTORE_PASS="${KEYSTORE_PASS:-android}"
    KEY_ALIAS="${KEY_ALIAS:-androiddebugkey}"
    KEY_PASS="${KEY_PASS:-android}"
    if [[ ! -f "${KEYSTORE_PATH}" ]]; then
        mkdir -p "$(dirname "${KEYSTORE_PATH}")"
        keytool -genkeypair -v \
            -keystore "${KEYSTORE_PATH}" \
            -storepass "${KEYSTORE_PASS}" \
            -alias "${KEY_ALIAS}" \
            -keypass "${KEY_PASS}" \
            -keyalg RSA \
            -keysize 2048 \
            -validity 10000 \
            -dname "CN=ClockAndCalendar,O=OpenSource,C=US" >/dev/null 2>&1
    fi

    SIGNED_APK="${WORK_DIR}/signed/$(basename "${APK_PATH}")"
    mkdir -p "$(dirname "${SIGNED_APK}")"
    "${APKSIGNER}" sign \
        --ks "${KEYSTORE_PATH}" \
        --ks-pass "pass:${KEYSTORE_PASS}" \
        --ks-key-alias "${KEY_ALIAS}" \
        --key-pass "pass:${KEY_PASS}" \
        --v1-signing-enabled true \
        --v2-signing-enabled false \
        --v3-signing-enabled false \
        --out "${SIGNED_APK}" \
        "${APK_PATH}"
    APK_PATH="${SIGNED_APK}"
fi

APK2BAR_ARGS=("${APK_PATH}" "${SDK_SHIM}" -t "${WORK_DIR}" -a "${PACKAGE_AUTHOR}")

log "Converting $(basename "${APK_PATH}") to BAR"
bash "${BB_TOOLS}/bin/apk2bar" "${APK2BAR_ARGS[@]}"

UNSIGNED_BAR="${WORK_DIR}/${BAR_BASENAME}"
[[ -f "${UNSIGNED_BAR}" ]] || die "apk2bar did not produce ${UNSIGNED_BAR}"

# --- Publish the unsigned BAR. ------------------------------------------------
mkdir -p "${OUT_DIR}"
cp -f "${UNSIGNED_BAR}" "${OUT_DIR}/${BAR_BASENAME}"

# --- Report. -----------------------------------------------------------------
log "BAR written to ${OUT_DIR}/${BAR_BASENAME}"
if command -v unzip >/dev/null 2>&1; then
    unzip -p "${OUT_DIR}/${BAR_BASENAME}" META-INF/MANIFEST.MF \
        | grep -E '^(Package-Name|Package-Version|Entry-Point-Type|Entry-Point):' \
        | sed 's/^/    /' || true
fi

warn "BAR is UNSIGNED. It only installs on a rooted PlayBook."
