// Renders each HTML page to a PNG of the exact size (deviceScaleFactor 1 = real pixels).
const { chromium } = require('playwright');
const jobs = require(process.argv[2]);
(async () => {
  const browser = await chromium.launch();
  for (const j of jobs) {
    const page = await browser.newPage({ viewport: { width: j.w, height: j.h }, deviceScaleFactor: 1 });
    await page.goto('file://' + j.html);
    await page.evaluate(() => document.fonts.ready);
    await page.waitForTimeout(150);
    require('fs').mkdirSync(require('path').dirname(j.png), { recursive: true });
    await page.screenshot({ path: j.png, clip: { x: 0, y: 0, width: j.w, height: j.h } });
    await page.close();
  }
  await browser.close();
})();
