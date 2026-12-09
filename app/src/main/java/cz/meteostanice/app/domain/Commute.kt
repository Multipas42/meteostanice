package cz.meteostanice.app.domain

/**
 * Cesta na kole: domov Slezákova (Husovice, ≈ stanice) → práce Jahodová 60, Brněnské Ivanovice.
 * Souřadnice práce z OpenStreetMap (Nominatim, adresní bod 494/60).
 * Azimut vzdušnou čarou (0° = sever, po směru hodinek), asi 7 km na SSE.
 */
object Commute {
    const val WORK_LAT = 49.15738
    const val WORK_LON = 16.65855
    const val TO_WORK_DEG = 163f
    const val TO_HOME_DEG = (TO_WORK_DEG + 180f) % 360f
}
