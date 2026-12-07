#!/usr/bin/env bash
set -euo pipefail

export ANDROID_SDK_ROOT=${HOME}/Android/Sdk
export QT_QPA_PLATFORM=xcb
/usr/lib/android-sdk/emulator/emulator -avd PlayBook_Sim -no-snapshot -no-audio -gpu swiftshader_indirect -show-kernel 


${ANDROID_SDK_ROOT}/platform-tools/adb devices
${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 shell getprop sys.boot_completed 2>&1 || true


${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 shell getprop sys.boot_completed
${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 shell wm size


${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 shell getprop sys.boot_completed

${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 install -r /home/jbrown/git/github.com/quantumcodeguild/clock-and-calendar/build/outputs/clock-and-calendar-modern.apk && ${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 shell am start -n com.quantumcodeguild.clockcalendar/.MainActivity
1


${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 exec-out screencap -p > /tmp/main_screen.png && ${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 logcat -d -s AndroidRuntime:E clockcalendar:* | tail -n 30

${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 shell input tap 620 200 && ${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 exec-out screencap -p > /tmp/main_screen.png

${ANDROID_SDK_ROOT}/platform-tools/adb -s emulator-5554 shell input tap 992 33
