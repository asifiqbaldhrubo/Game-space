#!/bin/sh
mkdir -p shots
adb install -g DhruboSensitivity.apk || exit 1
exec python3 .github/ui_test.py
