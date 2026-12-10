"""Vytvoří site/index.html: verze, změny, snímky obrazovek, odkaz ke stažení."""
import html, os, subprocess, datetime as dt
run = os.environ.get("GITHUB_RUN_NUMBER", "?"); ref = os.environ.get("GITHUB_REF_NAME", "")
sha = os.environ.get("GITHUB_SHA", "")[:7]
log = subprocess.run(["git", "log", "-15", "--pretty=%cd|%s", "--date=format:%d. %m. %H:%M"],
                     capture_output=True, text=True).stdout.strip().splitlines()
zmeny = "".join(f"<li><span>{html.escape(l.split('|',1)[0])}</span> {html.escape(l.split('|',1)[1])}</li>" for l in log)
# (soubor, popisek, ID stanice na WU – odkaz se otevře v nové záložce)
snimky = [("domov", "Domov", "IBRNO343"), ("prace", "Práce", "IBRNO816"), ("luha", "Luha", "IPOZLO9"),
          ("okrou", "Okrou", "IJIHLA59"), ("nastaveni", "Nastavení", None)]
def popisek(t, sid):
    if not sid: return t
    return (f'{t}<br><a href="https://www.wunderground.com/dashboard/pws/{sid}" target="_blank" '
            f'rel="noopener">{sid} ↗</a>')
figs = "".join(f'<figure><a href="{f}.png" target="_blank"><img src="{f}.png" alt="{t}" loading="lazy"></a><figcaption>{popisek(t, sid)}</figcaption></figure>'
               for f, t, sid in snimky if os.path.exists(f"site/{f}.png"))
radar = '<a href="radar.png" target="_blank"><img class="velky" src="radar.png" alt="Radar"></a>' if os.path.exists("site/radar.png") else "<p>Snímek radaru chybí.</p>"
ted = dt.datetime.now(dt.timezone(dt.timedelta(hours=1))).strftime("%d. %m. %Y %H:%M")
def stranka(soubor, aktivni, obsah):
    nav = "".join(f'<a class="tab{" on" if k == aktivni else ""}" href="{k}.html">{t}</a>'
                  for k, t in [("index", "Počasí"), ("radar", "Radar")])
    open(f"site/{soubor}.html", "w").write(f"""<!doctype html><html lang="cs"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Meteostanice – náhled verze 0.2.{run}</title>
<style>body{{font-family:system-ui,sans-serif;margin:0;background:#f4f5f7;color:#1b1c1e}}
header{{padding:20px 16px 0;background:#fff;border-bottom:1px solid #ddd}}h1{{margin:0;font-size:22px}}
.meta{{color:#555;margin-top:4px}}a.btn{{display:inline-block;margin-top:12px;background:#2e9e44;color:#fff;padding:10px 16px;border-radius:10px;text-decoration:none;font-weight:600}}
nav{{margin-top:14px;display:flex;gap:4px}}a.tab{{padding:10px 18px;text-decoration:none;color:#333;font-weight:600;border-radius:10px 10px 0 0}}a.tab.on{{background:#fff3b0}}
main{{padding:16px}}.grid{{display:grid;gap:16px;grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr))}}
figure{{margin:0}}img{{width:100%;height:auto;border-radius:18px;border:1px solid #ccc;background:#fff;display:block}}
img.velky{{width:auto;max-width:100%;max-height:calc(100vh - 40px);margin:0 auto}}
figcaption{{text-align:center;margin-top:6px;font-weight:600}}figcaption a{{font-weight:400;color:#1a5fb4}}ul{{padding-left:18px}}li span{{color:#777;margin-right:6px}}</style></head>
<body><header><h1>Meteostanice – náhled verze 0.2.{run}</h1>
<div class="meta">Větev {html.escape(ref)}, commit {sha} · snímky pořízeny {ted} v emulátoru (živá data)</div>
<a class="btn" href="https://github.com/Multipas42/meteostanice/releases/download/nejnovejsi/meteostanice.apk">Stáhnout tuto verzi</a>
<nav>{nav}</nav></header><main>{obsah}</main></body></html>""")

stranka("index", "index", f'<div class="grid">{figs}</div><h2>Poslední změny</h2><ul>{zmeny}</ul>')
stranka("radar", "radar", radar)
print("ok")
