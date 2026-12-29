#!/usr/bin/env bash
gradle :app:assembleDebug :app:assembleDebugAndroidTest -q
A=app.hearth.woodpile.debug; P=$A.test/androidx.test.runner.AndroidJUnitRunner; one=$(find app/build/outputs/apk/debug -name '*.apk' | head -1); two=$(find app/build/outputs/apk/androidTest -name '*.apk' | head -1)
for i in $(seq 1 14); do
  adb uninstall $A > /dev/null; adb uninstall $A.test > /dev/null
  adb reboot; adb wait-for-device; for k in $(seq 1 120); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 1; done
  for k in $(seq 1 30); do adb install -t "$one" > /dev/null 2>&1 && break; sleep 1; done; adb install -t "$two" > /dev/null
  adb shell settings put global hide_error_dialogs 1; adb logcat -c; timeout 100 adb shell am instrument -w -e class app.hearth.woodpile.DeviceAppTest "$P" > /tmp/o
  if grep -q "OK (1 test)" /tmp/o; then echo "COLD $i ok"; adb logcat -d | grep -o "PRESS.*" | head -3 | sed 's/^/LOGCAT /'; else echo "COLD $i $(grep -m2 -E 'never arrived|Error|crash|FAIL' /tmp/o | tr '\n' ' ' | cut -c1-900)"; adb logcat -d -v time | grep -E "Dropping|PRESS|ANR in|not responding" | tail -6 | sed 's/^/LOGCAT /' | cut -c1-260; fi
done
