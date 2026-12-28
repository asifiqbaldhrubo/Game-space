#!/bin/sh
mkdir -p shots
adb install -g DhruboGameEngine.apk || exit 1
# First launch warms the app up; the second is recorded.
adb shell am start -W -n com.dhrubo.gameengine/.MainActivity
sleep 8
adb shell am force-stop com.dhrubo.gameengine
adb shell "screenrecord --time-limit 20 /sdcard/intro.mp4" &
sleep 1
adb shell am start -n com.dhrubo.gameengine/.MainActivity
wait
adb pull /sdcard/intro.mp4 shots/intro.mp4
