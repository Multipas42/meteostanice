"""Stáhne poslední radar ČHMÚ a šedé pixely zprůhlední (stejně jako aplikace). Uloží tools/out/radar.png."""
import io, os, urllib.request, datetime as dt
from PIL import Image
UA = {"User-Agent": "Meteostanice-Android/0.2 (osobni aplikace)"}
os.makedirs("tools/out", exist_ok=True)
now = dt.datetime.now(dt.timezone.utc)
t = now - dt.timedelta(minutes=now.minute % 5, seconds=now.second, microseconds=now.microsecond)
for _ in range(12):
    try:
        url = ("https://opendata.chmi.cz/meteorology/weather/radar/composite/maxz/png/"
               f"pacz2gmaps3.z_max3d.{t:%Y%m%d.%H%M}.0.png")
        b = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=20).read()
        break
    except Exception:
        t -= dt.timedelta(minutes=5)
im = Image.open(io.BytesIO(b)).convert("RGBA")
px = im.load()
for y in range(im.height):
    for x in range(im.width):
        r, g, b_, a = px[x, y]
        if max(r, g, b_) - min(r, g, b_) < 24: px[x, y] = (0, 0, 0, 0)
im.save("tools/out/radar.png"); print("radar", t, im.size)
