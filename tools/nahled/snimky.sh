#!/usr/bin/env bash
# Spouští se v emulátoru (GitHub Actions): nainstaluje APK a nafotí obrazovky do site/.
set -x
APK=$1; OUT=site; mkdir -p $OUT
adb shell settings put global auto_time_zone 0
adb shell service call alarm 3 s16 Europe/Prague || true
adb shell setprop persist.sys.timezone Europe/Prague || true
adb shell settings put system screen_off_timeout 1800000
adb install -r -g "$APK"
PKG=cz.meteostanice.app
shot() { # název, extra argumenty, čekání
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/.MainActivity $2
  sleep $3
  adb exec-out screencap -p > $OUT/$1.png
}
# první spuštění: nechat stáhnout data
shot uvod "--ei stanice 0" 25
i=0
for n in domov prace luha okrou; do shot $n "--ei stanice $i" 20; i=$((i+1)); done
shot radar "--ei stanice 0 --es stranka radar" 30
shot nastaveni "--es stranka nastaveni" 8
rm -f $OUT/uvod.png
ls -la $OUT
