#!/usr/bin/env bash
# End-to-end check on an Android emulator (run by .github/workflows/e2e.yml).
# Installs the APK, grants the two permissions, turns on Demo mode, opens a
# "watched" app and takes screenshots every ~1.5 s so we can see the tint and Scrolly.
set -x

PKG=com.initindia.ghostscroll
APK=app/build/outputs/apk/debug/app-debug.apk
OUT=e2e-out
mkdir -p "$OUT"

# wait until the phone has fully started and is unlocked (usage stats only work then)
for i in $(seq 1 60); do
  adb shell dumpsys activity users | grep -q "RUNNING_UNLOCKED" && break
  sleep 2
done
adb shell wm dismiss-keyguard
adb shell input keyevent 82
sleep 20

adb install -r "$APK"
adb shell appops set $PKG GET_USAGE_STATS allow
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell appops get $PKG > "$OUT/appops.txt"

# Demo mode on, and treat the Clock app as a watched app for the test.
# (Not Settings: Android hides all overlays on top of Settings for security.)
cat > /tmp/settings.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="demo_mode" value="true" />
    <set name="force_watched">
        <string>com.google.android.deskclock</string>
        <string>com.android.deskclock</string>
        <string>com.google.android.contacts</string>
        <string>com.android.contacts</string>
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

# "Show Scrolly now" button on the home screen
adb shell uiautomator dump /sdcard/home.xml
adb pull /sdcard/home.xml "$OUT/00-app-ui.xml"
TB=$(grep -o 'text="Show Scrolly now[^"]*"[^>]*bounds="[^"]*"' "$OUT/00-app-ui.xml" | grep -o 'bounds="[^"]*"' | grep -o '[0-9]\+' | tr '\n' ' ')
set -- $TB
if [ -n "$4" ]; then
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  for f in 1 2 3 4 5 6; do sleep 0.5; adb exec-out screencap -p > "$OUT/01-test-flight-$f.png"; done
  sleep 2
  adb shell uiautomator dump /sdcard/home2.xml
  adb pull /sdcard/home2.xml "$OUT/01-after-test-ui.xml"
fi

# let the emulator settle and close any "app isn't responding" dialogs
sleep 15
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb shell input keyevent KEYCODE_HOME
sleep 5
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS

# open the "watched" app
adb shell am start -W -a android.intent.action.SHOW_ALARMS
START=$(date +%s)
while true; do
  NOW=$(date +%s)
  EL=$((NOW - START))
  [ "$EL" -gt 50 ] && break
  adb exec-out screencap -p > "$OUT/watched-$(printf '%03d' "$EL")s-$(date +%N | cut -c1-2).png"
  [ $((EL % 10)) -eq 0 ] && adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
  sleep 0.3
done

adb shell dumpsys activity services $PKG > "$OUT/services.txt"
adb shell dumpsys window windows > "$OUT/windows.txt"

# ---- Scary mode: dark Scrolly, scary messages and sounds ----
adb shell am force-stop $PKG
adb shell "run-as $PKG sed -i 's#<boolean name=\"demo_mode\" value=\"true\" />#<boolean name=\"demo_mode\" value=\"true\" /><boolean name=\"scary_mode\" value=\"true\" />#' shared_prefs/ghost_scroll_settings.xml"
adb shell "run-as $PKG cat shared_prefs/ghost_scroll_settings.xml" > "$OUT/prefs-scary.txt"
adb shell am start -W -n $PKG/.MainActivity
sleep 6
adb shell am start -W -a android.intent.action.SHOW_ALARMS
START=$(date +%s)
while true; do
  EL=$(( $(date +%s) - START ))
  [ "$EL" -gt 50 ] && break
  adb exec-out screencap -p > "$OUT/scary-$(printf '%03d' "$EL")s-$(date +%N | cut -c1-2).png"
  sleep 0.3
done

# leave the watched app for a moment, then come back (session should continue)
adb shell input keyevent KEYCODE_HOME
sleep 3
adb exec-out screencap -p > "$OUT/80-home.png"
adb shell am start -W -a android.intent.action.SHOW_ALARMS
sleep 4
adb exec-out screencap -p > "$OUT/81-back-in-watched.png"

# ---- catch test: slow straight flight across the middle, tap Scrolly ----
adb shell "run-as $PKG sed -i 's#<boolean name=\"demo_mode\" value=\"true\" />#<boolean name=\"demo_mode\" value=\"true\" /><boolean name=\"test_flight\" value=\"true\" />#' shared_prefs/ghost_scroll_settings.xml"
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/.MainActivity
sleep 6
adb shell am start -W -a android.intent.action.SHOW_ALARMS
adb logcat -c
SIZE=$(adb shell wm size | sed 's/.*: //' | tr -d '\r')
W=${SIZE%x*}; H=${SIZE#*x}
for i in $(seq 1 90); do
  adb logcat -d -s GhostScroll:I | grep -q "Scrolly flying" && break
  sleep 1
done
sleep 3.6   # Scrolly is near the middle after ~4 s of his 8 s test flight
DPI=$(adb shell wm density | sed 's/.*: //' | tr -d '\r')
GH=$(( 150 * 120 / 190 * DPI / 160 ))
adb shell input tap $((W / 2)) $((H * 4 / 10 + GH / 2))
sleep 1
adb exec-out screencap -p > "$OUT/90-caught.png"
adb shell uiautomator dump /sdcard/c.xml
adb pull /sdcard/c.xml "$OUT/90-caught-ui.xml"
# tap "Yes, keep watching" (overlays are not in uiautomator dumps, so tap by position)
adb shell input tap $(( W / 2 - 72 * DPI / 160 )) $(( H * 4 / 10 + GH + 91 * DPI / 160 ))
sleep 1.5
adb exec-out screencap -p > "$OUT/91-after-yes.png"
adb logcat -d -s GhostScroll:I > "$OUT/logcat-catch.txt"

# back to Ghost Scroll to see the status card
adb shell am start -W -n $PKG/.MainActivity
sleep 15
adb exec-out screencap -p > "$OUT/99-app-after.png"
adb shell uiautomator dump /sdcard/ui.xml
adb pull /sdcard/ui.xml "$OUT/99-app-after-ui.xml"
adb shell dumpsys activity activities > "$OUT/activities.txt"
# scroll down to the settings and capture them
for n in 1 2 3 4 5; do
  adb shell input swipe $((W / 2)) $((H * 8 / 10)) $((W / 2)) $((H * 2 / 10)) 300
  sleep 1.5
  adb exec-out screencap -p > "$OUT/98-settings-$n.png"
  adb shell uiautomator dump /sdcard/s$n.xml
  adb pull /sdcard/s$n.xml "$OUT/98-settings-$n-ui.xml"
done

adb logcat -d -s GhostScroll:V AndroidRuntime:E > "$OUT/logcat-ghostscroll.txt"
adb logcat -d -b all > "$OUT/logcat-full.txt"
exit 0
