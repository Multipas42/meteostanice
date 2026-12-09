package cz.meteostanice.app.domain

/**
 * Směr cesty na kole vzdušnou čarou (azimut, 0° = sever, po směru hodinek).
 * Domov Slezákova (Husovice, ≈ stanice) → práce Jahodová (Brno-Tuřany): asi 8 km na SSE.
 * Odhad z polohy ulic, číslo popisné neověřeno – dá se doladit.
 */
object Commute {
    const val TO_WORK_DEG = 155f
    const val TO_HOME_DEG = (TO_WORK_DEG + 180f) % 360f
}
