$ErrorActionPreference = 'Stop'

$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) {
    $adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
}

& $adb get-state
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

& .\gradlew.bat :app:installDebug
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

& $adb shell am start -W -n sk.styk.martin.apkanalyzer/.ui.ApkAnalyzerActivity
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Start-Sleep -Seconds 2
& $adb shell pidof sk.styk.martin.apkanalyzer
if ($LASTEXITCODE -ne 0) {
    throw 'Apk Analyzer is not running. Check adb logcat for a startup crash.'
}
