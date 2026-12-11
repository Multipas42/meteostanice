#!/usr/bin/env bash
# Snímky tabletové verze v emulátoru s Androidem 7.0 nastaveným na rozlišení
# tabletu Asus ZenPad 3S 10 (1536 × 2048, 320 dpi, na výšku).
set -x
APK=$1; OUT=tablet-snimky; mkdir -p $OUT
adb shell settings put global auto_time_zone 0
adb shell setprop persist.sys.timezone Europe/Prague || true
adb shell settings put system screen_off_timeout 1800000
adb shell wm size 1536x2048
adb shell wm density 320
sleep 15
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb install -r -g "$APK"
PKG=cz.meteostanice.app.tablet
adb shell am start -n $PKG/cz.meteostanice.app.MainActivity
sleep 90
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb exec-out screencap -p > $OUT/pocasi.png
adb shell am force-stop $PKG
adb shell am start -n $PKG/cz.meteostanice.app.MainActivity --es stranka radar
sleep 40
adb exec-out screencap -p > $OUT/radar.png
# tlačítko ▶ vlevo nahoře na liště s časy → animace, snímek po doběhnutí
adb shell input tap 58 210
sleep 30
adb exec-out screencap -p > $OUT/radar-konec.png
adb logcat -d -s AndroidRuntime:E System.err:W | tail -80 || true
ls -la $OUT
