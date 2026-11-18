#!/usr/bin/env bash
# End-to-end check on an Android emulator (run by .github/workflows/e2e.yml).
# Installs the APK, grants the two permissions, turns on Demo mode, opens a
# "watched" app and takes screenshots every ~1.5 s so we can see the tint and Scrolly.
set -x

PKG=com.initindia.ghostscroll
APK=app/build/outputs/apk/debug/app-debug.apk
OUT=e2e-out
mkdir -p "$OUT"

adb install -r "$APK"
adb shell appops set $PKG GET_USAGE_STATS allow
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell appops get $PKG > "$OUT/appops.txt"

# Demo mode on, and treat the Settings app as a watched app for the test.
cat > /tmp/settings.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="demo_mode" value="true" />
    <set name="force_watched">
        <string>com.android.settings</string>
    </set>
</map>
XML
adb push /tmp/settings.xml /data/local/tmp/settings.xml
adb shell "run-as $PKG mkdir -p shared_prefs"
adb shell "run-as $PKG cp /data/local/tmp/settings.xml shared_prefs/ghost_scroll_settings.xml"
adb shell "run-as $PKG cat shared_prefs/ghost_scroll_settings.xml" > "$OUT/prefs.txt"

adb logcat -c
adb shell am start -W -n $PKG/.MainActivity
sleep 5
adb exec-out screencap -p > "$OUT/00-app.png"

# open the "watched" app
adb shell am start -W -a android.settings.SETTINGS
START=$(date +%s)
while true; do
  NOW=$(date +%s)
  EL=$((NOW - START))
  [ "$EL" -gt 75 ] && break
  adb exec-out screencap -p > "$OUT/watched-$(printf '%03d' "$EL")s-$(date +%N | cut -c1-2).png"
  sleep 1
done

adb shell dumpsys activity services $PKG > "$OUT/services.txt"
adb shell dumpsys window windows > "$OUT/windows.txt"

# back to Ghost Scroll to see the status card
adb shell am start -W -n $PKG/.MainActivity
sleep 3
adb exec-out screencap -p > "$OUT/99-app-after.png"

adb logcat -d -s GhostScroll:V AndroidRuntime:E > "$OUT/logcat-ghostscroll.txt"
adb logcat -d > "$OUT/logcat-full.txt"
exit 0
