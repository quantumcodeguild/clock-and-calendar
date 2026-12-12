#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
TARGET="all" # playbook | modern | all
SIGN_MODE="${SIGN_MODE:-signed}" # signed | unsigned | both
APP_VERSION_SUFFIX="${APP_VERSION_SUFFIX:-}"
APP_VERSION_OVERRIDE="${APP_VERSION_OVERRIDE:-}"
APP_VERSION_CODE_OVERRIDE="${APP_VERSION_CODE_OVERRIDE:-}"
VERSION_FILE="${ROOT_DIR}/gradle.properties"

usage() {
    cat <<'EOF'
Usage: ./scripts/build-apk.sh [playbook|modern|all] [options]

Build the app APKs. The default is a signed build using the local debug
keystore unless release signing environment variables are supplied.

Options:
  --signed            Produce signed APKs only (default)
  --unsigned          Produce unsigned APKs only
  --both              Produce both signed and unsigned APKs
  --version-suffix S  Append S to appVersion (e.g. -pr.abc1234)
  -h, --help          Show this help

Environment:
  APP_VERSION_OVERRIDE       Override appVersion entirely
  APP_VERSION_CODE_OVERRIDE  Override appVersionCode
  APP_VERSION_SUFFIX         Suffix appended to appVersion
  KEYSTORE_PATH              Signing keystore (default: build/debug.keystore)
  KEYSTORE_PASS              Keystore password
  KEY_ALIAS                  Key alias
  KEY_PASS                   Key password

Outputs (build/outputs/):
  clock-and-calendar-<variant>.apk            signed
  clock-and-calendar-<variant>-unsigned.apk   unsigned
EOF
}

read_property() {
    local key="$1"
    sed -n "s/^[[:space:]]*${key}[[:space:]]*=[[:space:]]*//p" "${VERSION_FILE}" \
        | tail -n 1 \
        | tr -d '[:space:]'
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        playbook|modern|all)
            TARGET="$1"
            shift
            ;;
        --signed)
            SIGN_MODE="signed"
            shift
            ;;
        --unsigned)
            SIGN_MODE="unsigned"
            shift
            ;;
        --both)
            SIGN_MODE="both"
            shift
            ;;
        --version-suffix)
            [[ $# -ge 2 ]] || { echo "ERROR: --version-suffix requires a value." >&2; exit 1; }
            APP_VERSION_SUFFIX="$2"
            shift 2
            ;;
        --version-suffix=*)
            APP_VERSION_SUFFIX="${1#*=}"
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            echo "ERROR: Unknown argument: $1" >&2
            usage >&2
            exit 1
            ;;
    esac
done

case "${SIGN_MODE}" in
    signed|unsigned|both) ;;
    *)
        echo "ERROR: SIGN_MODE must be signed, unsigned, or both (got '${SIGN_MODE}')." >&2
        exit 1
        ;;
esac

if [[ ! -f "${VERSION_FILE}" ]]; then
    echo "ERROR: ${VERSION_FILE} not found. It must define appVersion and appVersionCode." >&2
    exit 1
fi

BASE_APP_VERSION="$(read_property appVersion)"
BASE_APP_VERSION_CODE="$(read_property appVersionCode)"
APP_VERSION="${APP_VERSION_OVERRIDE:-${BASE_APP_VERSION}${APP_VERSION_SUFFIX}}"
APP_VERSION_CODE="${APP_VERSION_CODE_OVERRIDE:-${BASE_APP_VERSION_CODE}}"
if [[ ! "${APP_VERSION}" =~ ^[0-9]+\.[0-9]+\.[0-9]+([-+][0-9A-Za-z.-]+)?$ ]]; then
    echo "ERROR: appVersion '${APP_VERSION}' is not valid SemVer." >&2
    exit 1
fi
if [[ ! "${APP_VERSION_CODE}" =~ ^[1-9][0-9]*$ ]]; then
    echo "ERROR: appVersionCode '${APP_VERSION_CODE}' must be a positive integer." >&2
    exit 1
fi

if [[ -z "${ANDROID_SDK_ROOT:-}" && -z "${ANDROID_HOME:-}" ]]; then
    if [[ -d "${HOME}/Android/Sdk/platforms" ]]; then
        ANDROID_SDK_ROOT="${HOME}/Android/Sdk"
    else
        ANDROID_SDK_ROOT="/usr/lib/android-sdk"
    fi
else
    ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME}}"
fi
if [[ ! -d "${ANDROID_SDK_ROOT}" ]]; then
    echo "ERROR: Android SDK not found. Set ANDROID_SDK_ROOT or ANDROID_HOME." >&2
    exit 1
fi

# Locate latest installed build-tools
BUILD_TOOLS_DIR="${ANDROID_BUILD_TOOLS_DIR:-}"
if [[ -z "${BUILD_TOOLS_DIR}" ]]; then
    BUILD_TOOLS_DIR="$(find "${ANDROID_SDK_ROOT}/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1 || true)"
fi
if [[ -z "${BUILD_TOOLS_DIR}" || ! -x "${BUILD_TOOLS_DIR}/aapt" ]]; then
    echo "ERROR: Android build-tools (with aapt, d8, zipalign, apksigner) not found under ${ANDROID_SDK_ROOT}/build-tools." >&2
    exit 1
fi

# Locate android.jar (preferring android-34 or highest installed platform; android-10 also works)
ANDROID_JAR="${ANDROID_PLATFORM_JAR:-}"
if [[ -z "${ANDROID_JAR}" && -d "${ANDROID_SDK_ROOT}/platforms" ]]; then
    ANDROID_JAR="$(find "${ANDROID_SDK_ROOT}/platforms" -name android.jar | sort -V | tail -n 1 || true)"
fi
if [[ -z "${ANDROID_JAR}" || ! -f "${ANDROID_JAR}" ]]; then
    echo "ERROR: No android.jar found under ${ANDROID_SDK_ROOT}/platforms." >&2
    echo "Install a platform with: sdkmanager \"platforms;android-34\"" >&2
    exit 1
fi

AAPT="${BUILD_TOOLS_DIR}/aapt"
D8="${BUILD_TOOLS_DIR}/d8"
ZIPALIGN="${BUILD_TOOLS_DIR}/zipalign"
APKSIGNER="${BUILD_TOOLS_DIR}/apksigner"

# Ephemeral local debug keystore (gitignored) unless release keystore env vars are supplied
KEYSTORE_PATH="${KEYSTORE_PATH:-${ROOT_DIR}/build/debug.keystore}"
KEYSTORE_PASS="${KEYSTORE_PASS:-android}"
KEY_ALIAS="${KEY_ALIAS:-androiddebugkey}"
KEY_PASS="${KEY_PASS:-android}"

WANT_SIGNED=0
WANT_UNSIGNED=0
case "${SIGN_MODE}" in
    signed) WANT_SIGNED=1 ;;
    unsigned) WANT_UNSIGNED=1 ;;
    both) WANT_SIGNED=1; WANT_UNSIGNED=1 ;;
esac

if [[ "${WANT_SIGNED}" -eq 1 && ! -f "${KEYSTORE_PATH}" ]]; then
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

build_variant() {
    local variant="$1"
    local manifest=""
    local sign_args=()

    if [[ "${variant}" == "playbook" ]]; then
        manifest="${ROOT_DIR}/app/src/main/AndroidManifest.xml"
        # PlayBook apk2bar requires v1 JAR signature only
        sign_args=(--v1-signing-enabled true --v2-signing-enabled false --v3-signing-enabled false)
    elif [[ "${variant}" == "modern" ]]; then
        manifest="${ROOT_DIR}/app/src/modern/AndroidManifest.xml"
        sign_args=(--v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true)
    else
        echo "Unknown variant: ${variant}" >&2
        exit 1
    fi

    # Mirror the Gradle productFlavor versionNameSuffix so the version shown in
    # Settings identifies which APK flavor is installed.
    local app_version_name="${APP_VERSION}-${variant}"
    local work_dir="${ROOT_DIR}/build/apk-${variant}"
    local gen_dir="${work_dir}/gen"
    local classes_dir="${work_dir}/classes"
    local dex_dir="${work_dir}/dex"
    local out_dir="${ROOT_DIR}/build/outputs"

    rm -rf "${work_dir}"
    mkdir -p "${gen_dir}" "${classes_dir}" "${dex_dir}" "${out_dir}"

    echo "=== Building ${variant} APK ==="

    # 1. Compile resources & generate R.java + base APK using classic aapt
    "${AAPT}" package -f -m \
        -M "${manifest}" \
        -S "${ROOT_DIR}/app/src/main/res" \
        -I "${ANDROID_JAR}" \
        --version-code "${APP_VERSION_CODE}" \
        --version-name "${app_version_name}" \
        --replace-version \
        -J "${gen_dir}" \
        -F "${work_dir}/unaligned.apk"

    # 2. Compile Java 8 sources
    local java_sources=()
    while IFS= read -r -d '' file; do
        java_sources+=("$file")
    done < <(find "${ROOT_DIR}/app/src/main/java" "${gen_dir}" -name '*.java' -print0)

    javac -source 8 -target 8 \
        -bootclasspath "${ANDROID_JAR}" \
        -classpath "${ANDROID_JAR}" \
        -d "${classes_dir}" \
        "${java_sources[@]}"

    # 3. Convert classfiles to Dalvik DEX targeting API 10 (Gingerbread)
    local class_files=()
    while IFS= read -r -d '' file; do
        class_files+=("$file")
    done < <(find "${classes_dir}" -name '*.class' -print0)

    "${D8}" --min-api 10 \
        --lib "${ANDROID_JAR}" \
        --output "${dex_dir}" \
        "${class_files[@]}"

    # 4. Add classes.dex into APK
    (cd "${dex_dir}" && "${AAPT}" add "${work_dir}/unaligned.apk" classes.dex >/dev/null)

    # 5. Zipalign (required for both signed and unsigned artifacts)
    "${ZIPALIGN}" -f -p 4 "${work_dir}/unaligned.apk" "${work_dir}/aligned.apk"

    # 6. Emit unsigned APK if requested
    if [[ "${WANT_UNSIGNED}" -eq 1 ]]; then
        local unsigned_apk="${out_dir}/clock-and-calendar-${variant}-unsigned.apk"
        cp -f "${work_dir}/aligned.apk" "${unsigned_apk}"
        echo "Built (unsigned): ${unsigned_apk}"
    fi

    # 7. Sign APK if requested
    if [[ "${WANT_SIGNED}" -eq 1 ]]; then
        local final_apk="${out_dir}/clock-and-calendar-${variant}.apk"
        "${APKSIGNER}" sign \
            --ks "${KEYSTORE_PATH}" \
            --ks-pass "pass:${KEYSTORE_PASS}" \
            --ks-key-alias "${KEY_ALIAS}" \
            --key-pass "pass:${KEY_PASS}" \
            "${sign_args[@]}" \
            --out "${final_apk}" \
            "${work_dir}/aligned.apk"

        "${APKSIGNER}" verify "${final_apk}"
        echo "Built & verified (signed): ${final_apk}"
    fi
}

case "${TARGET}" in
    playbook)
        build_variant playbook
        ;;
    modern)
        build_variant modern
        ;;
    all)
        build_variant playbook
        build_variant modern
        ;;
    *)
        echo "Usage: $0 [playbook|modern|all]" >&2
        exit 1
        ;;
esac
