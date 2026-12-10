"""Z hotové náhledové stránky (složka site/ z gh-pages) udělá JEDEN soubor HTML
s obrázky vloženými přímo do stránky – pro artifact na claude.ai (GitHub Pages
bývá z firemní sítě blokovaný).  Použití: python3 artefakt.py <slozka_site> <vystup.html>"""
import base64, html, os, re, sys

site, out = sys.argv[1], sys.argv[2]
idx = open(os.path.join(site, "index.html"), encoding="utf-8").read()
nadpis = re.search(r"<h1>(.*?)</h1>", idx).group(1)
meta = re.search(r'<div class="meta">(.*?)</div>', idx).group(1)
zmeny = re.search(r"<ul>(.*?)</ul>", idx, re.S).group(1)
snimky = [("domov", "Domov", "IBRNO343"), ("prace", "Práce", "IBRNO816"),
          ("luha", "Luha", "IPOZLO9"), ("okrou", "Okrou", "IJIHLA105")]
APK = "https://github.com/Multipas42/meteostanice/releases/download/nejnovejsi/meteostanice.apk"


def obr(f):
    p = os.path.join(site, f + ".png")
    return "data:image/png;base64," + base64.b64encode(open(p, "rb").read()).decode() if os.path.exists(p) else None


figs = ""
for f, t, sid in snimky:
    src = obr(f)
    if not src:
        continue
    figs += (f'<figure><button class="zoom" aria-label="Zvětšit {t}"><img src="{src}" alt="{t}"></button>'
             f'<figcaption>{t}<br><a href="https://www.wunderground.com/dashboard/pws/{sid}" target="_blank" '
             f'rel="noopener">{sid} ↗</a></figcaption></figure>')
r = obr("radar")
radar = (f'<button class="zoom r" aria-label="Zvětšit radar"><img class="velky" src="{r}" alt="Radar"></button>'
         if r else "<p>Snímek radaru chybí.</p>")

open(out, "w", encoding="utf-8").write(f"""<!DOCTYPE html><html lang="cs"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Meteostanice – náhled</title>
<meta name="claude:search" content="Náhled nové verze aplikace Meteostanice: snímky obrazovek jednotlivých meteostanic z emulátoru, snímek radaru, seznam posledních změn a odkaz ke stažení APK. Záložky Počasí a Radar, kliknutím se snímek zvětší.">
<style>
/* VOICE: věcný náhled před aktualizací. IDEA: kontrolní tabule snímků. PICTURE: samotné snímky telefonu.
   COLOUR: stejné jako aplikace – bílá, světle žlutá aktivní záložka, zelené tlačítko. TYPE: systémové písmo. LAYOUT: hlavička, záložky, řada snímků. */
:root{{color-scheme:light dark;--bg:light-dark(#f4f5f7,#16181b);--card:light-dark(#fff,#202328);--ink:light-dark(#1b1c1e,#e8e9eb);--mut:light-dark(#555,#a6abb2);--line:light-dark(#ddd,#33373d);--on:light-dark(#fff3b0,#5c5320);--link:light-dark(#1a5fb4,#8cb8ff)}}
:root[data-theme=light]{{color-scheme:light}}:root[data-theme=dark]{{color-scheme:dark}}
*{{box-sizing:border-box;min-width:0}}
body{{font:16px/1.5 system-ui,sans-serif;margin:0;background:var(--bg);color:var(--ink);overflow-x:clip}}
header{{padding:20px 16px 0;background:var(--card);border-bottom:1px solid var(--line)}}h1{{margin:0;font-size:22px}}
.meta{{color:var(--mut);margin-top:4px}}a.btn{{display:inline-block;margin-top:12px;background:#2e9e44;color:#fff;padding:10px 16px;border-radius:10px;text-decoration:none;font-weight:600}}
nav{{margin-top:14px;display:flex;gap:4px}}nav a{{padding:10px 18px;text-decoration:none;color:var(--ink);font-weight:600;border-radius:10px 10px 0 0;min-height:44px}}nav a.on{{background:var(--on)}}
main{{padding:16px}}section[hidden]{{display:none}}
.grid{{display:flex;gap:16px;overflow-x:auto;justify-content:safe center;padding-bottom:8px;scroll-snap-type:x mandatory}}
figure{{margin:0;flex:0 0 auto;scroll-snap-align:center}}
button.zoom{{all:unset;cursor:zoom-in;display:block}}button.zoom:focus-visible{{outline:3px solid var(--link);border-radius:18px}}
img{{height:calc(100vh - 70px);width:auto;max-width:92vw;object-fit:contain;border-radius:18px;border:1px solid var(--line);background:#fff;display:block}}
button.zoom.r{{margin:0 auto}}
figcaption{{text-align:center;margin-top:6px;font-weight:600}}figcaption a,a{{color:var(--link)}}figcaption a{{font-weight:400}}
ul{{padding-left:18px}}li span{{color:var(--mut);margin-right:6px}}
#lb{{position:fixed;inset:0;background:rgba(0,0,0,.85);display:none;overflow:auto;cursor:zoom-out;z-index:9}}#lb.on{{display:block}}
#lb img{{height:auto;max-width:none;width:auto;margin:16px auto;border:0;border-radius:0}}
</style></head><body>
<header><h1>{nadpis}</h1><div class="meta">{meta}</div>
<a class="btn" href="{APK}" target="_blank" rel="noopener">Stáhnout tuto verzi</a>
<nav><a href="#pocasi" data-t="pocasi">Počasí</a><a href="#radar" data-t="radar">Radar</a></nav></header>
<main><section id="s-pocasi"><div class="grid">{figs}</div><h2>Poslední změny</h2><ul>{zmeny}</ul></section>
<section id="s-radar" hidden>{radar}</section></main>
<div id="lb" role="dialog" aria-label="Snímek v plném rozlišení"><img alt=""></div>
<script>{{
const lb=document.getElementById('lb'),li=lb.querySelector('img');
const ukaz=()=>{{const t=location.hash==='#radar'?'radar':'pocasi';
for(const k of ['pocasi','radar'])document.getElementById('s-'+k).hidden=k!==t;
for(const a of document.querySelectorAll('nav a'))a.classList.toggle('on',a.dataset.t===t)}};
addEventListener('hashchange',ukaz);ukaz();
for(const b of document.querySelectorAll('button.zoom'))b.addEventListener('click',()=>{{li.src=b.querySelector('img').src;lb.classList.add('on')}});
lb.addEventListener('click',()=>lb.classList.remove('on'));
addEventListener('keydown',e=>{{if(e.key==='Escape')lb.classList.remove('on')}});
}}</script></body></html>""")
print(out, os.path.getsize(out))
