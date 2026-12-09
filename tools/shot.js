const { chromium } = require('playwright');
(async () => {
  const b = await chromium.launch({ args: ['--use-gl=swiftshader', '--enable-unsafe-swiftshader'] });
  const p = await b.newPage({ viewport: { width: 370, height: 655 }, deviceScaleFactor: 2.7 });
  p.on('console', m => console.log('console:', m.text()));
  for (const km of (process.env.KMS || '17').split(',')) {
    await p.goto(`http://localhost:8000/tools/radar_preview.html?km=${km}`);
    await p.waitForFunction('window.HOTOVO === true', null, { timeout: 60000 }).catch(e => console.log('timeout', e.message));
    await p.waitForTimeout(1500);
    await p.screenshot({ path: `tools/out/nahled-${km}.jpg`, quality: 70, type: 'jpeg' });
    console.log('ok', km);
  }
  const s = await p.evaluate(() => map.getStyle().layers.map(l => l.id + ':' + (l.layout && l.layout.visibility || 'v')).join(' '));
  console.log('VRSTVY', s);
  await b.close();
})();
