"""Jednorázově: souřadnice adresy práce přes Nominatim (OSM)."""
import json, urllib.request, urllib.parse
q = urllib.parse.urlencode({"street": "60 Jahodová", "city": "Brno", "country": "Czechia", "format": "json", "limit": 3})
r = urllib.request.urlopen(urllib.request.Request("https://nominatim.openstreetmap.org/search?" + q,
    headers={"User-Agent": "Meteostanice-Android/0.2 (osobni aplikace)"}), timeout=20)
for x in json.load(r): print("GEO", x["lat"], x["lon"], x["display_name"])
q = urllib.parse.urlencode({"street": "Jahodová", "city": "Brno", "country": "Czechia", "format": "json", "limit": 3})
r = urllib.request.urlopen(urllib.request.Request("https://nominatim.openstreetmap.org/search?" + q,
    headers={"User-Agent": "Meteostanice-Android/0.2 (osobni aplikace)"}), timeout=20)
for x in json.load(r): print("ULICE", x["lat"], x["lon"], x["display_name"])
