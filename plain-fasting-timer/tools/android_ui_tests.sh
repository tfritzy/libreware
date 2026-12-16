#!/bin/sh
set -u
adb shell rm -rf /data/local/tmp/ui
(cd android && sh ./gradlew --no-daemon connectedDebugAndroidTest 2>&1 | tee ui-tests.log)
status=$(grep -q "BUILD SUCCESSFUL" android/ui-tests.log && echo 0 || echo 1)
mkdir -p build/ui-screens
adb pull /data/local/tmp/ui/. build/ui-screens/ || true
exit "$status"
