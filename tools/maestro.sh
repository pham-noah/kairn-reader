#!/usr/bin/env bash
# Maestro: the UI paths that only exist on a device — the "Open with" import, tab
# switching, a page turning under a real renderer. The JVM suites cannot reach these.
#
#   tools/maestro.sh                    every flow in .maestro/, in order
#   tools/maestro.sh 04_reader          one flow (name or path)
#   tools/maestro.sh --with-book [flow] push the androidTest EPUB and import it first
#
# Needs: a device on adb (an emulator is booted for you if none is attached), Java 17+
# (Android Studio's JBR is used by default), and the Maestro CLI — default
# $LOCALAPPDATA/maestro/maestro/bin/maestro, override with MAESTRO=/path/to/maestro.
#
# Measured on this machine, AVD `neotube_35` headless at 1080x2400:
#   cold headless boot 25 s, warm emulator + 4 flows 2m 0s, one flow 20-35 s.
#   `tools/gate.sh full` before those runs: 1m 9s, tests=399 failures=0.
#
# Two habits this script encodes, both learned the hard way:
#   * an emulator that has been up for a while can develop crashing system services, and
#     Maestro then dies with "Device server died during 'deviceInfo'". A fresh boot fixes it,
#     so the boot path here is the default rather than a fallback.
#   * `-gpu swiftshader_indirect` is what keeps a headless AVD from falling over during
#     screenshots; `-memory 4096` stops the driver being the thing that gets killed.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
# adb.exe and the emulator are native Windows binaries: they cannot read an MSYS /f/... path.
if command -v cygpath >/dev/null 2>&1; then ROOT=$(cygpath -m "$ROOT"); fi
SDK=${ANDROID_SDK_ROOT:-${LOCALAPPDATA:-$HOME}/Android/Sdk}
ADB="$SDK/platform-tools/adb.exe"
EMULATOR="$SDK/emulator/emulator.exe"
AVD=${MAESTRO_AVD:-neotube_35}
MAESTRO=${MAESTRO:-${LOCALAPPDATA:-$HOME}/maestro/maestro/bin/maestro}
export JAVA_HOME=${JAVA_HOME:-"C:/Program Files/Android/Android Studio/jbr"}
export MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

[ -x "$ADB" ] || { echo "no adb at $ADB (set ANDROID_SDK_ROOT)" >&2; exit 1; }
[ -x "$MAESTRO" ] || [ -n "$(command -v maestro || true)" ] || {
  echo "no Maestro CLI; set MAESTRO= to maestro's bin/maestro" >&2; exit 1; }
[ -x "$MAESTRO" ] || MAESTRO=maestro

WITH_BOOK=0
case "${1:-}" in
  --with-book) WITH_BOOK=1; shift ;;
esac

# Resolve the flows: a bare name matches .maestro/<name>*, otherwise pass them through.
if [ "$#" -eq 0 ]; then
  FLOWS=("$ROOT"/.maestro/*.yaml)
else
  FLOWS=()
  for arg in "$@"; do
    if [ -f "$arg" ]; then FLOWS+=("$arg")
    else
      match=("$ROOT"/.maestro/*"$arg"*)
      [ -f "${match[0]}" ] || { echo "no flow matching $arg" >&2; exit 1; }
      FLOWS+=("${match[0]}")
    fi
  done
fi

device() { "$ADB" devices | awk '$2 == "device" { print $1; exit }'; }

if [ -z "$(device)" ]; then
  echo "no device attached; booting $AVD headless"
  "$EMULATOR" -avd "$AVD" -no-window -no-audio -no-boot-anim \
    -gpu swiftshader_indirect -no-snapshot -memory 4096 >/dev/null 2>&1 &
  for _ in $(seq 1 60); do
    [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
    sleep 2
  done
fi
export ANDROID_SERIAL=$(device)
[ -n "$ANDROID_SERIAL" ] || { echo "device never came up" >&2; exit 1; }

APK="$ROOT/Kairn/app/build/outputs/apk/debug/app-debug.apk"
if [ ! -f "$APK" ]; then
  echo "no debug APK; running the full gate first"
  "$ROOT/tools/gate.sh" full
fi
"$ADB" install -r "$APK" >/dev/null

if [ "$WITH_BOOK" = "1" ]; then
  FIXTURE="$ROOT/Kairn/app/src/androidTest/assets/paging-ltr.epub"
  "$ADB" push "$FIXTURE" /sdcard/Download/paging-ltr.epub >/dev/null
  # The app's own VIEW filter is the import path, so this exercises what a reader does.
  "$ADB" shell am start -a android.intent.action.VIEW \
    -d file:///sdcard/Download/paging-ltr.epub -t application/epub+zip >/dev/null
  sleep 3
fi

"$MAESTRO" test "${FLOWS[@]}"
