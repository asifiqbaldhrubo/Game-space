"""Drives the installed release APK: save values, record a batch, restart, check it persisted."""
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

PKG = "com.dhrubo.sensitivity"

def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True, check=False).stdout

def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    return list(ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml")).iter("node"))

def find(text, scrolls=8):
    for _ in range(scrolls):
        for n in nodes():
            if n.get("text", "").startswith(text):
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                return (x1 + x2) // 2, (y1 + y2) // 2
        adb("shell", "input", "swipe", "500", "1700", "500", "800", "400")
        time.sleep(1)
    shot("failed")
    sys.exit("Not found on screen: " + text)

def tap(text):
    x, y = find(text)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.5)

def shot(name):
    open(f"shots/{name}.png", "wb").write(adb("exec-out", "screencap", "-p"))

def launch():
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-W", "-n", PKG + "/.MainActivity")
    time.sleep(6)

adb("logcat", "-c")
launch(); shot("1-setup")
tap("I checked these")
shot("2-dashboard")
tap("Calibrate"); shot("3-calibrate")
tap("10 shots"); tap("Start batch")
for _ in range(3):
    tap("Headshot")
shot("4-record")
launch()                       # an open batch must survive a restart
tap("Calibrate"); find("Shot 3 of 10")
tap("Save early")
tap("History"); find("Headshot rate"); shot("5-history")
tap("Profiles"); find("#1 Baseline"); shot("6-profiles")
tap("Dashboard"); tap("Device, DPI"); find("Read from Android"); shot("7-device")
if PKG.encode() in adb("logcat", "-d", "-b", "crash"):
    sys.exit("The app crashed")
print("UI test passed")
