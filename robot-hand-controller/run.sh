#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

# Optional project-local overrides.
if [[ -f ".env" ]]; then
  # shellcheck disable=SC1091
  set -a
  source ".env"
  set +a
fi

: "${LISTEN_ADDR:=:8081}"
: "${WS_PATH:=/ws}"
: "${SERIAL_BAUD:=9600}"
: "${SAFE_MOVE_MS:=1500}"
: "${IDLE_WAIT_SECONDS:=30}"
: "${IDLE_STEP_MS:=5000}"
: "${COMMAND_BATCH_SIZE:=0}"
: "${COMMAND_BATCH_DELAY_MS:=50}"
: "${DRY_RUN:=false}"

if [[ -n "${ROBOT_COMMAND_MODE:-}" ]]; then
  COMMAND_MODE_VALUE="${ROBOT_COMMAND_MODE}"
elif [[ -n "${COMMAND_MODE:-}" && "${COMMAND_MODE}" != "unix2003" ]]; then
  COMMAND_MODE_VALUE="${COMMAND_MODE}"
else
  COMMAND_MODE_VALUE="single-t"
fi

export LISTEN_ADDR WS_PATH SERIAL_BAUD SAFE_MOVE_MS IDLE_WAIT_SECONDS IDLE_STEP_MS COMMAND_BATCH_SIZE COMMAND_BATCH_DELAY_MS DRY_RUN
export ROBOT_COMMAND_MODE="${COMMAND_MODE_VALUE}"

serial_candidates() {
  case "$(uname -s)" in
    Darwin)
      printf '%s\n' \
        /dev/cu.usbserial* \
        /dev/cu.wchusbserial* \
        /dev/cu.SLAB_USBtoUART* \
        /dev/cu.usbmodem*
      ;;
    *)
      printf '%s\n' \
        /dev/serial/by-id/* \
        /dev/ttyUSB* \
        /dev/ttyACM* \
        /dev/ttyAMA* \
        /dev/serial0 \
        /dev/ttyS*
      ;;
  esac
}

list_available_ports() {
  local found=false
  local candidate
  while IFS= read -r candidate; do
    if [[ -e "$candidate" ]]; then
      printf '  %s\n' "$candidate" >&2
      found=true
    fi
  done < <(serial_candidates)

  if [[ "$found" == "false" ]]; then
    echo "  <no supported serial ports found>" >&2
  fi
}

pick_serial_port() {
  local matches=()
  local c
  while IFS= read -r c; do
    if [[ -e "$c" ]]; then
      matches+=("$c")
    fi
  done < <(serial_candidates)

  if [[ ${#matches[@]} -eq 0 ]]; then
    return 1
  fi

  # Keep priority from serial_candidates().
  SERIAL_PORT="${matches[0]}"
  export SERIAL_PORT

  if [[ ${#matches[@]} -gt 1 ]]; then
    echo "warning: multiple serial devices found; using: ${SERIAL_PORT}" >&2
    printf 'others:\n' >&2
    printf '  %s\n' "${matches[@]:1}" >&2
  fi
}

if [[ "${DRY_RUN}" != "true" && -n "${SERIAL_PORT:-}" && ! -e "${SERIAL_PORT}" ]]; then
  echo "warning: SERIAL_PORT=${SERIAL_PORT} does not exist; trying auto-detect instead." >&2
  unset SERIAL_PORT
fi

if [[ "${DRY_RUN}" != "true" && -z "${SERIAL_PORT:-}" ]]; then
  if ! pick_serial_port; then
    echo "error: SERIAL_PORT is not set and no supported serial device was found." >&2
    echo "hint: connect the controller board or set SERIAL_PORT in .env" >&2
    echo "available ports:" >&2
    list_available_ports
    exit 1
  fi
fi

if [[ "${DRY_RUN}" == "true" ]]; then
  echo "start: LISTEN_ADDR=${LISTEN_ADDR} SERIAL_PORT=<dry-run> SERIAL_BAUD=${SERIAL_BAUD} SAFE_MOVE_MS=${SAFE_MOVE_MS} COMMAND_MODE=${ROBOT_COMMAND_MODE} DRY_RUN=true"
else
  echo "start: LISTEN_ADDR=${LISTEN_ADDR} SERIAL_PORT=${SERIAL_PORT:-<auto>} SERIAL_BAUD=${SERIAL_BAUD} SAFE_MOVE_MS=${SAFE_MOVE_MS} COMMAND_MODE=${ROBOT_COMMAND_MODE} DRY_RUN=false"
fi

exec go run ./cmd/robot-hand-controller
