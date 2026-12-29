#!/usr/bin/env bash
gradle :app:installDebug :app:installDebugAndroidTest -q
P=$(adb shell pm list instrumentation | tr -d '\r' | grep woodpile | sed 's/instrumentation:\([^ ]*\).*/\1/'); A=app.hearth.woodpile.debug; echo "runner $P"
for i in $(seq 1 60); do adb shell pm clear $A > /dev/null; timeout 100 adb shell am instrument -w -e class app.hearth.woodpile.DeviceAppTest "$P" > /tmp/o; if grep -q "OK (1 test)" /tmp/o; then echo "COLD $i ok"; else echo "COLD $i $(grep -m2 -E 'DIAGNOSIS|Error|crash|FAIL' /tmp/o | tr '\n' ' ' | cut -c1-900)"; fi; done
