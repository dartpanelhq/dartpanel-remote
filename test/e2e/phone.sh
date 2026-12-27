#!/bin/bash
adb install -r "$(find app-out -name '*rc.apk' | head -1)" || exit 1
adb logcat -c; adb shell am start -W -n com.dartpanel.remote/.MainActivity
mkdir -p shots; OUT="$PWD/shots" node test/e2e/drive.js
