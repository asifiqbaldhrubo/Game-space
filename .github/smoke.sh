#!/bin/sh
# Opens each tab, takes a picture and fails on any crash.
mkdir -p shots
adb install -g DhruboGameEngine.apk || exit 1
adb logcat -c
fail=0
adb shell am start -W -n com.dhrubo.gameengine/.MainActivity
sleep 1
adb exec-out screencap -p > shots/intro.png
for tab in 0 1 2; do
  adb shell am force-stop com.dhrubo.gameengine
  adb shell am start -W -n com.dhrubo.gameengine/.MainActivity --ei tab $tab
  sleep 12
  adb exec-out screencap -p > shots/tab$tab.png
  adb shell pidof com.dhrubo.gameengine || fail=1
done
adb shell am force-stop com.dhrubo.gameengine
adb shell am start -W -n com.dhrubo.gameengine/.MainActivity --ei tab 0
sleep 10
for i in 1 2 3 4 5 6 7; do adb shell input swipe 540 1800 540 800 800; sleep 3; adb exec-out screencap -p > shots/lab$i.png; done
adb logcat -d -b crash > shots/crash.txt
grep -q "com.dhrubo.gameengine" shots/crash.txt && fail=1
exit $fail
