#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
TARGET="${1:-all}" # playbook | modern | all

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

    # 5. Zipalign
    "${ZIPALIGN}" -f -p 4 "${work_dir}/unaligned.apk" "${work_dir}/aligned.apk"

    # 6. Sign APK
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
    echo "Built & verified: ${final_apk}"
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
