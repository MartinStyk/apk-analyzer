#!/usr/bin/env bash
set -euo pipefail

if command -v adb >/dev/null 2>&1; then
    adb_command=adb
else
    adb_command="${ANDROID_HOME:?Set ANDROID_HOME or add adb to PATH}/platform-tools/adb"
fi

"$adb_command" get-state

bash ./gradlew :app:installDebug

"$adb_command" shell am start -W -n sk.styk.martin.apkanalyzer/.ui.ApkAnalyzerActivity

sleep 2
if ! "$adb_command" shell pidof sk.styk.martin.apkanalyzer; then
    printf '%s\n' 'Apk Analyzer is not running. Check adb logcat for a startup crash.' >&2
    exit 1
fi
