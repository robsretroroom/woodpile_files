#!/usr/bin/env bash
# on-android.sh [arguments for gradle]: the tests on the emulator that runs. When one fails or everything stands still, it says which test
# was running and what Android wrote down.
adb logcat -G 16M; adb logcat -v time > /tmp/android.log 2>/dev/null & log=$!
timeout -k 20 15m tools/patient.sh gradle :app:connectedDebugAndroidTest "$@"; e=$?
kill $log 2>/dev/null
if [ "$e" != 0 ]; then
  [ "$e" = 124 ] && echo "::error::The tests on Android stood still for too long"
  echo "---- the tests"; grep -E "TestRunner.*(started|finished|failed)" /tmp/android.log | tail -40
  echo "---- what Android wrote"; grep -E "AndroidRuntime|FATAL|ANR|lowmemory|vold|FuseDaemon|TestRunner|hearth.woodpile" /tmp/android.log | tail -200 | cut -c1-300
fi
exit $e
