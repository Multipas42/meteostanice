"""Náhled radaru stejnou logikou jako aplikace (RadarScreen.kt) – spouští se v CI, kde je přístup na internet.
Výstup: JPEG v base64 do logu (mezi značkami), aby šel prohlédnout bez stahování artefaktů."""
import base64, io, math, sys, urllib.request, datetime as dt
from PIL import Image, ImageDraw

LAT, LON = 49.218, 16.631
WIDTH_KM = float(sys.argv[1]) if len(sys.argv) > 1 else 17.0
W, H = 1080, 1700           # zhruba mapa v telefonu (px)
ALPHA = 0.55
WEST, EAST, SOUTH, NORTH = 11.267, 20.770, 48.047, 52.167
UA = {"User-Agent": "Meteostanice-Android/0.2 (osobni aplikace)"}

def mx(lon): return (lon + 180) / 360
def my(lat):
    r = math.radians(lat); return (1 - math.log(math.tan(r) + 1 / math.cos(r)) / math.pi) / 2
def km(k, lat): return k / (40075.016686 * math.cos(math.radians(lat)))
def get(url):
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=20) as r: return r.read()
    except Exception as e:
        print("chyba", url, e); return None

width = km(WIDTH_KM, LAT)
scale = W / width
cx, cy = mx(LON), my(LAT)
left, top = cx - width / 2, cy - (H / scale) / 2
z = max(6, min(12, math.floor(math.log2(W / (width * 512)))))
n = 2 ** z
print("zoom", z)
img = Image.new("RGB", (W, H), (232, 232, 232))
for ty in range(math.floor(top * n), math.floor((top + H / scale) * n) + 1):
    for tx in range(math.floor(left * n), math.floor((left + width) * n) + 1):
        b = get(f"https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{tx}/{ty}@2x.png")
        if not b: continue
        t = Image.open(io.BytesIO(b)).convert("RGB")
        l, tp = round((tx / n - left) * scale), round((ty / n - top) * scale)
        r, bt = round(((tx + 1) / n - left) * scale), round(((ty + 1) / n - top) * scale)
        img.paste(t.resize((r - l, bt - tp), Image.BILINEAR), (l, tp))

now = datetime = dt.datetime.now(dt.timezone.utc)
t = now - dt.timedelta(minutes=now.minute % 5, seconds=now.second, microseconds=now.microsecond)
radar = None
for _ in range(12):
    b = get("https://opendata.chmi.cz/meteorology/weather/radar/composite/maxz/png/"
            f"pacz2gmaps3.z_max3d.{t:%Y%m%d.%H%M}.0.png")
    if b: radar = Image.open(io.BytesIO(b)).convert("RGBA"); print("radar", t); break
    t -= dt.timedelta(minutes=5)
if radar:
    px = radar.load()
    for y in range(radar.height):
        for x in range(radar.width):
            r, g, b_, a = px[x, y]
            if max(r, g, b_) - min(r, g, b_) < 24: px[x, y] = (0, 0, 0, 0)
    rl, rt = (mx(WEST) - left) * scale, (my(NORTH) - top) * scale
    rw, rh = (mx(EAST) - mx(WEST)) * scale, (my(SOUTH) - my(NORTH)) * scale
    # výřez z radaru odpovídající oknu, zvětšený bilineárně
    sx0 = (0 - rl) / rw * radar.width; sy0 = (0 - rt) / rh * radar.height
    sx1 = (W - rl) / rw * radar.width; sy1 = (H - rt) / rh * radar.height
    crop = radar.transform((W, H), Image.EXTENT, (sx0, sy0, sx1, sy1), Image.BILINEAR)
    a = crop.getchannel("A").point(lambda v: int(v * ALPHA)); crop.putalpha(a)
    img = Image.alpha_composite(img.convert("RGBA"), crop).convert("RGB")
d = ImageDraw.Draw(img)
sx, sy = (cx - left) * scale, (cy - top) * scale
d.ellipse((sx - 18, sy - 18, sx + 18, sy + 18), fill="white"); d.ellipse((sx - 13, sy - 13, sx + 13, sy + 13), fill=(186, 26, 26))
out = io.BytesIO(); img.resize((W // 2, H // 2)).save(out, "JPEG", quality=80)
print("NAHLED-ZACATEK"); print(base64.b64encode(out.getvalue()).decode()); print("NAHLED-KONEC")
