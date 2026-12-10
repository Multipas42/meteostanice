#!/usr/bin/env bash
# Spouští se v emulátoru (GitHub Actions): nainstaluje APK a nafotí obrazovky do site/.
set -x
APK=$1; OUT=site; mkdir -p $OUT
adb shell settings put global auto_time_zone 0
adb shell service call alarm 3 s16 Europe/Prague || true
adb shell setprop persist.sys.timezone Europe/Prague || true
adb shell settings put system screen_off_timeout 1800000
# Bez systémových hlášek „… isn't responding“ na snímcích
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put secure anr_show_background 0 || true
sleep 20
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb install -r -g "$APK"
PKG=cz.meteostanice.app
shot() { # název, extra argumenty, čekání
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/.MainActivity $2
  sleep $3
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
  sleep 1
  adb exec-out screencap -p > $OUT/$1.png
}
# první spuštění: nechat stáhnout data
shot uvod "--ei stanice 0" 25
i=0
for n in domov prace luha okrou; do shot $n "--ei stanice $i" 40; i=$((i+1)); done
shot radar "--ei stanice 0 --es stranka radar" 50
rm -f $OUT/uvod.png
# chyby aplikace do logu (ladění náhledu)
adb logcat -d -s AndroidRuntime:E System.err:W | tail -60 || true
ls -la $OUT
