#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
DEFAULT_BAR="${ROOT_DIR}/build/outputs/clock-and-calendar-playbook.bar"

BB_TOOLS_DIR="${BB_TOOLS_DIR:-}"
BAR_PATH="${PLAYBOOK_BAR:-${DEFAULT_BAR}}"
DEVICE="${PLAYBOOK_DEVICE:-169.254.0.1}"
PASSWORD="${PLAYBOOK_PASSWORD:-}"
LAUNCH=1

usage() {
    cat <<'EOF'
Usage: ./scripts/deploy-bar.sh [options]

Install a built .bar package on a BlackBerry PlayBook over the network.

Uses blackberry-deploy when it works and automatically retries through the
Development Mode web installer (appInstaller.cgi) when the legacy TLS handshake
fails. The fallback uses install-bar.py from a sibling playbook-root checkout;
run that repository's "root-playbook.sh download" first.

Options:
  --device <ip>       PlayBook IP address (default: 169.254.0.1 over USB,
                      or set PLAYBOOK_DEVICE)
  --password <pass>   PlayBook device password (or set PLAYBOOK_PASSWORD)
  --bar <file>        BAR file to install (default: build/outputs/clock-and-calendar-playbook.bar)
  --no-launch         Install without launching the app
  -h, --help          Show this help

Environment:
  PLAYBOOK_DEVICE       Default PlayBook IP address (169.254.0.1)
  PLAYBOOK_PASSWORD     Default PlayBook device password
  PLAYBOOK_BAR          Default BAR file
  PLAYBOOK_INSTALL_BAR  Path to playbook-root's install-bar.py fallback helper
  PLAYBOOK_ROOT_REPO    Path to the playbook-root checkout (default: ../playbook-root)
  BB_TOOLS_DIR          BlackBerry tools directory containing bin/blackberry-deploy

Examples:
  # Default Development Mode address over USB
  ./scripts/deploy-bar.sh

  # Wi-Fi address
  ./scripts/deploy-bar.sh --device 192.168.1.42

  PLAYBOOK_DEVICE=192.168.1.42 \
  PLAYBOOK_PASSWORD='secret' \
  ./scripts/deploy-bar.sh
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
        --device)
            [[ $# -ge 2 ]] || die "--device requires an IP address"
            DEVICE="$2"
            shift 2
            ;;
        --password)
            [[ $# -ge 2 ]] || die "--password requires a value"
            PASSWORD="$2"
            shift 2
            ;;
        --bar)
            [[ $# -ge 2 ]] || die "--bar requires a file path"
            BAR_PATH="$2"
            shift 2
            ;;
        --no-launch)
            LAUNCH=0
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

[[ -f "${BAR_PATH}" ]] || die "BAR not found: ${BAR_PATH} (run ./scripts/build-bar.sh --build first)"

find_deploy() {
    local candidate
    for candidate in \
        "${BB_TOOLS_DIR}" \
        "${ROOT_DIR}/build/tools/blackberry.tools.SDK" \
        "${HOME}/blackberry.tools.SDK" \
        "/opt/blackberry.tools.SDK"; do
        [[ -n "${candidate}" && -f "${candidate}/bin/blackberry-deploy" ]] || continue
        printf '%s\n' "${candidate}/bin/blackberry-deploy"
        return 0
    done
    return 1
}

DEPLOY_BIN="$(find_deploy || true)"
if [[ -z "${DEPLOY_BIN}" ]]; then
    die "blackberry-deploy not found. Run ./scripts/build-bar.sh once, or set BB_TOOLS_DIR."
fi

[[ -n "${DEVICE}" ]] || die "PlayBook IP address is empty."

if [[ -z "${PASSWORD}" ]]; then
    [[ -t 0 ]] || die "No password specified. Use --password <pass> or set PLAYBOOK_PASSWORD."
    read -r -s -p "PlayBook device password: " PASSWORD
    printf '\n'
fi

find_installer() {
    local candidate
    for candidate in \
        "${PLAYBOOK_INSTALL_BAR:-}" \
        "${PLAYBOOK_ROOT_REPO:+${PLAYBOOK_ROOT_REPO}/scripts/install-bar.py}" \
        "${ROOT_DIR}/scripts/install-bar.py" \
        "${ROOT_DIR}/../playbook-root/scripts/install-bar.py" \
        "${HOME}/git/github.com/quantumcodeguild/playbook-root/scripts/install-bar.py"; do
        [[ -n "${candidate}" && -f "${candidate}" ]] || continue
        printf '%s\n' "${candidate}"
        return 0
    done
    return 1
}

install_via_cgi() {
    local cgi
    cgi="$(find_installer || true)"
    command -v python3 >/dev/null 2>&1 || die "python3 is required for the appInstaller.cgi fallback."
    [[ -n "${cgi}" ]] || die "Web installer helper not found. Set PLAYBOOK_INSTALL_BAR or PLAYBOOK_ROOT_REPO, or check out playbook-root next to this repo."
    python3 "${cgi}" \
        --bar "${BAR_PATH}" \
        --device "${DEVICE}" \
        --password "${PASSWORD}"
    if [[ "${LAUNCH}" -eq 1 ]]; then
        log "Installed. Launch Clock & Calendar from the PlayBook home screen."
    fi
}

# Unsigned BARs only install on a rooted PlayBook.
if command -v unzip >/dev/null 2>&1; then
    if ! unzip -l "${BAR_PATH}" | grep -q 'META-INF/AUTHOR\.SF'; then
        warn "BAR appears to be unsigned; this only installs on a rooted PlayBook."
    fi
fi

deploy_args=(-device "${DEVICE}" -password "${PASSWORD}")
DEPLOY_LOG="$(mktemp)"
trap 'rm -f "${DEPLOY_LOG}"' EXIT

log "Installing $(basename "${BAR_PATH}")"
DEPLOY_RC=0
set +e
if [[ "${LAUNCH}" -eq 1 ]]; then
    bash "${DEPLOY_BIN}" -installApp -launchApp "${deploy_args[@]}" "${BAR_PATH}" 2>&1 | tee "${DEPLOY_LOG}"
else
    bash "${DEPLOY_BIN}" -installApp "${deploy_args[@]}" "${BAR_PATH}" 2>&1 | tee "${DEPLOY_LOG}"
fi
DEPLOY_RC=${PIPESTATUS[0]}
set -e

if grep -qi 'peer not authenticated' "${DEPLOY_LOG}"; then
    warn "blackberry-deploy cannot negotiate the PlayBook's legacy TLS."
    log "Retrying with the Development Mode web installer (appInstaller.cgi)."
    install_via_cgi
elif [[ "${DEPLOY_RC}" -ne 0 ]]; then
    die "blackberry-deploy failed (exit ${DEPLOY_RC})."
fi

log "Deployment complete."
