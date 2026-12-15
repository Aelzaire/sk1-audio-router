#!/system/bin/sh
# Prints everything useful for an Audio Router bug report.
# Run it on the SK1 as root, with something playing if the problem is about playback:
#
#   adb push tools/diagnose.sh /data/local/tmp/
#   adb shell su -c "sh /data/local/tmp/diagnose.sh"
#
# Then paste the whole output into the issue.

echo "=== Device ==="
echo "model:    $(getprop ro.product.model)"
echo "android:  $(getprop ro.build.version.release) (sdk $(getprop ro.build.version.sdk))"
echo "firmware: $(getprop ro.build.display.id)"
echo "app:      $(dumpsys package com.sk1.audiorouter | grep -m1 versionName | tr -d ' ')"

echo
echo "=== Audio mixer (HDMI / optical) ==="
tinymix | grep -iE "spdif|hdmi|format"

echo
echo "=== Surround setting ==="
echo "encoded_surround_output = $(settings get global encoded_surround_output)  (0 auto, 1 none, 2 always, 3 manual)"
echo "enabled formats         = $(settings get global encoded_surround_output_enabled_formats)"

echo
echo "=== Accessibility service ==="
echo "enabled services: $(settings get secure enabled_accessibility_services)"
echo "accessibility_enabled: $(settings get secure accessibility_enabled)"

echo
echo "=== App in front ==="
dumpsys activity activities | grep -m2 -E "topResumedActivity|mResumedActivity"

echo
echo "=== Audio Router settings ==="
cat /data/data/com.sk1.audiorouter/shared_prefs/router.xml 2>/dev/null || echo "(no settings file yet)"
