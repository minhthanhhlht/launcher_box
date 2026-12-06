#!/usr/bin/env bash
# Chạy bên trong emulator (do android-emulator-runner gọi). Chụp màn hình launcher ở 1920x720.
set -x
mkdir -p screenshots
APK=app/build/outputs/apk/debug/app-debug.apk

adb install -r "$APK"
adb shell wm size 1920x720
adb shell wm density 240
sleep 3

adb shell cmd package set-home-activity com.car.launcher/.MainActivity
adb shell am start -n com.car.launcher/.MainActivity
sleep 8
adb exec-out screencap -p > screenshots/1-home.png

# Mở danh sách app (nút Apps trên dock)
adb shell input tap 84 360
sleep 3
adb exec-out screencap -p > screenshots/2-apps.png

adb logcat -d -s AndroidRuntime:E > screenshots/crash.log || true
