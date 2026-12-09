# Meteostanice

Android aplikace, která zobrazuje aktuální data z meteostanice Weather Underground
**IBRNO343 – Slezak Hill** (Brno). Jen pro osobní, nekomerční použití.

## Jak získat APK

V telefonu otevři odkaz
https://github.com/Multipas42/meteostanice/releases/download/nejnovejsi/meteostanice.apk
a stažený soubor nainstaluj (Android se zeptá na povolení instalace z neznámých zdrojů).
Odkaz vede vždy na poslední sestavení.

APK je podepsané pevným ladicím klíčem (`debug.keystore`), takže každá nová verze
jde nainstalovat přes starou bez odinstalace.

## Co aplikace umí

- Aktuální data stanice z veřejné stránky Weather Underground (teplota, pocitová, rosný bod,
  vlhkost, vítr s nárazy a směrem, srážky, tlak, UV, sluneční záření), v metrických jednotkách.
- Obnova podle nastaveného intervalu (výchozí 5 min), jen když je aplikace otevřená; ruční obnova stažením dolů.
- Červený pruh s důvodem, když se data nedaří načíst; upozornění, když stanice neposílá data.
- Podbarvení dlaždic srážek a větru podle hodnot.
- Nastavení: zdroj, interval, jednotka větru (m/s, km/h, obojí), práh offline, API klíč, stanice.

## Technologie

Kotlin, Jetpack Compose, Material 3. Minimum Android 8.0.

Plán aplikace: viz projektový dokument „Meteostanice IBRNO343 – analýza a plán aplikace“.
