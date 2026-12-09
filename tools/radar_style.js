// Zjednodušení stylu Positron: bez ulic, budov a drobností – jen obce, čtvrti, hlavní silnice, voda.
// Stejná pravidla používá aplikace (RadarScreen.kt → HIDE_LAYER_PARTS).
const HIDE = ['minor', 'path', 'service', 'building', 'highway_name_other', 'aeroway', 'tunnel',
  'railway', 'poi', 'housenumber', 'park_outline', 'highway-name-minor', 'highway-name-path'];
function simplifyStyle(map) {
  for (const l of map.getStyle().layers) {
    if (HIDE.some(h => l.id.includes(h))) map.setLayoutProperty(l.id, 'visibility', 'none');
  }
}
