#!/usr/bin/env bash
# Snímky tabletové verze v emulátoru s Androidem 7.0 nastaveným na rozlišení
# tabletu Asus ZenPad 3S 10 (1536 × 2048, 320 dpi, na výšku).
set -x
APK=$1; OUT=tablet-snimky; mkdir -p $OUT
adb shell settings put global auto_time_zone 0
adb shell setprop persist.sys.timezone Europe/Prague || true
adb shell settings put system screen_off_timeout 1800000
# na výšku jako tablet na stole
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell wm size; adb shell wm density
sleep 15
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb install -r -g "$APK"
PKG=cz.meteostanice.app.tablet
adb shell am start -n $PKG/cz.meteostanice.app.MainActivity
sleep 90
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb exec-out screencap -p > $OUT/pocasi.png
# a na šířku
adb shell settings put system user_rotation 0
sleep 15
adb exec-out screencap -p > $OUT/pocasi-sirka.png
adb shell settings put system user_rotation 1
sleep 5
adb shell am force-stop $PKG
adb shell am start -n $PKG/cz.meteostanice.app.MainActivity --es stranka radar
sleep 40
adb exec-out screencap -p > $OUT/radar.png
# klepnutí doprostřed mapy spustí animaci, snímek po doběhnutí
adb shell input tap 768 1300
sleep 30
adb exec-out screencap -p > $OUT/radar-konec.png
adb logcat -d -s AndroidRuntime:E System.err:W | tail -80 || true
ls -la $OUT
