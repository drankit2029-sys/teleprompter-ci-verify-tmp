#!/usr/bin/env bash
set +e

LABEL="$1"
APK="$2"
WIDTH="${3:-0}"
HEIGHT="${4:-0}"
DENSITY="${5:-0}"
EXTRA_FLAGS="${6:-}"

OUT_DIR="ci-reports/${LABEL}"
mkdir -p "$OUT_DIR"

ARGS=(
  --serial emulator-5554
  --label "$LABEL"
  --adb adb
  --apk "$APK"
  --out "$OUT_DIR"
)
if [ "$WIDTH" -gt 0 ] && [ "$HEIGHT" -gt 0 ]; then
  ARGS+=(--width "$WIDTH" --height "$HEIGHT")
fi
if [ "$DENSITY" -gt 0 ]; then
  ARGS+=(--density "$DENSITY")
fi
if [ -n "$EXTRA_FLAGS" ]; then
  # shellcheck disable=SC2206
  ARGS+=($EXTRA_FLAGS)
fi

python3 scripts/ruthless_verify.py "${ARGS[@]}"
VERIFY_RC=$?

if command -v opencode >/dev/null 2>&1; then
  timeout 180 opencode run -m opencode/hy4-flash-free --auto \
    "You are a ruthless QA auditor on ${LABEL} (emulator-5554 live via adb). Read FEATURE_INVENTORY.md, ${OUT_DIR}/REPORT.md, ${OUT_DIR}/layout_warnings.json, and ${OUT_DIR}/logcat.txt. Inspect any FAIL/SKIP or layout clipping/overlap on the live emulator using adb + uiautomator dump (checking portrait and landscape), and write a concise audit report to ${OUT_DIR}/OPENCODE_AUDIT.md." \
    > "${OUT_DIR}/opencode_stdout.log" 2>&1
  echo "opencode_rc=$?" >> "${OUT_DIR}/opencode_stdout.log"
fi

exit "$VERIFY_RC"
