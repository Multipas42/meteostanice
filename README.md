# Meteostanice

Android aplikace, která zobrazuje aktuální data z meteostanice Weather Underground
**IBRNO343 – Slezak Hill** (Brno). Jen pro osobní, nekomerční použití.

## Jak získat APK

1. Na GitHubu otevři záložku **Actions** → poslední běh „Sestavení APK“.
2. Dole v sekci **Artifacts** stáhni `meteostanice-apk` (zip s `app-debug.apk`).
3. APK pošli do telefonu a nainstaluj (Android se zeptá na povolení instalace z neznámých zdrojů).

APK je podepsané pevným ladicím klíčem (`debug.keystore`), takže každá nová verze
jde nainstalovat přes starou bez odinstalace.

## Technologie

Kotlin, Jetpack Compose, Material 3. Minimum Android 8.0.

Plán aplikace: viz projektový dokument „Meteostanice IBRNO343 – analýza a plán aplikace“.
