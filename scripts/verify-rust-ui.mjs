import { mkdir, writeFile } from "node:fs/promises";
import { chromium } from "playwright";

const url = process.env.TIDELY_URL || "http://127.0.0.1:3002";
const outDir = process.env.TIDELY_SCREENSHOT_DIR || "/tmp/tidely-rust";
const viewports = [
  { name: "desktop", width: 1280, height: 800 },
  { name: "mobile", width: 390, height: 844 },
];

await mkdir(outDir, { recursive: true });
const browser = await chromium.launch({
  executablePath: process.env.CHROME_PATH || "/usr/bin/google-chrome",
  args: ["--no-sandbox", "--disable-gpu"],
});

const failures = [];
const report = {};

for (const viewport of viewports) {
  const page = await browser.newPage({ viewport, deviceScaleFactor: 1 });
  const consoleErrors = [];
  page.on("console", (msg) => {
    if (msg.type() === "error") consoleErrors.push(msg.text());
  });
  page.on("pageerror", (err) => consoleErrors.push(String(err)));

  await page.goto(url, { waitUntil: "networkidle" });
  await page.waitForSelector(".tide-chart", { timeout: 20000 });
  await page.waitForSelector(".summary-value", { timeout: 20000 });
  await page.waitForTimeout(500);

  const snapshot = await page.evaluate(() => {
    const pick = (sel) => {
      const el = document.querySelector(sel);
      if (!el) return null;
      const box = el.getBoundingClientRect();
      const style = getComputedStyle(el);
      return {
        text: el.textContent?.replace(/\s+/g, " ").trim() ?? "",
        box: { x: box.x, y: box.y, w: box.width, h: box.height },
        font: style.fontFamily,
        fontSize: style.fontSize,
        color: style.color,
      };
    };
    return {
      documentTitle: document.title,
      h1: document.querySelector("h1")?.textContent?.replace(/\s+/g, " ").trim(),
      bodyFont: getComputedStyle(document.body).fontFamily,
      h1Font: getComputedStyle(document.querySelector("h1")).fontFamily,
      header: pick(".app-header"),
      chart: pick(".chart-panel"),
      schedule: pick(".schedule-panel"),
      summary: pick(".summary-grid"),
      station: pick(".station-banner"),
      overflowX: document.documentElement.scrollWidth - document.documentElement.clientWidth,
      fonts: [...document.fonts].filter((f) => f.status === "loaded").map((f) => `${f.family} ${f.weight}`),
    };
  });

  await page.screenshot({ path: `${outDir}/${viewport.name}.png`, fullPage: true });
  await page.screenshot({ path: `${outDir}/${viewport.name}-viewport.png`, fullPage: false });

  if (snapshot.documentTitle !== "Tidely @ Whitstable") {
    failures.push(`${viewport.name}: document.title ${snapshot.documentTitle}`);
  }
  if (snapshot.h1 !== "Tidely @ Whitstable") {
    failures.push(`${viewport.name}: h1 ${snapshot.h1}`);
  }
  if (!snapshot.bodyFont.includes("Source Sans 3")) {
    failures.push(`${viewport.name}: body font ${snapshot.bodyFont}`);
  }
  if (!snapshot.h1Font.includes("Fraunces")) {
    failures.push(`${viewport.name}: h1 font ${snapshot.h1Font}`);
  }
  if (!snapshot.fonts.some((f) => f.startsWith("Fraunces"))) {
    failures.push(`${viewport.name}: Fraunces not loaded`);
  }
  if (!snapshot.fonts.some((f) => f.startsWith("Source Sans 3"))) {
    failures.push(`${viewport.name}: Source Sans 3 not loaded`);
  }
  if (snapshot.overflowX > 1) {
    failures.push(`${viewport.name}: overflowX ${snapshot.overflowX}`);
  }
  if (consoleErrors.length) {
    failures.push(`${viewport.name}: console ${consoleErrors.join(" | ")}`);
  }

  const chart = page.locator(".tide-chart");
  const box = await chart.boundingBox();
  if (!box) {
    failures.push(`${viewport.name}: chart missing`);
  } else {
    const before = await page.locator("[data-testid=scrub-readout]").textContent();
    await page.mouse.move(box.x + box.width * 0.65, box.y + box.height * 0.45);
    await page.waitForTimeout(150);
    const after = await page.locator("[data-testid=scrub-readout]").textContent();
    await page.screenshot({ path: `${outDir}/${viewport.name}-scrub.png`, fullPage: false });
    if (!after || after === before) {
      failures.push(`${viewport.name}: scrub readout did not change (${before} -> ${after})`);
    }
  }

  await page.locator(".menu-btn").click();
  await page.waitForSelector(".menu-dropdown");
  await page.screenshot({ path: `${outDir}/${viewport.name}-menu.png`, fullPage: true });
  await page.locator(".menu-location").click();
  await page.waitForSelector("#select-shore-dialog");
  await page.screenshot({ path: `${outDir}/${viewport.name}-picker.png`, fullPage: true });

  await page.fill("#place-search", "Brighton");
  await page.waitForSelector(".search-results button", { timeout: 20000 });
  await page.locator(".search-results button").first().click();
  await page.waitForSelector("#select-shore-dialog", { state: "detached", timeout: 10000 });
  await page.waitForFunction(() => document.title.startsWith("Tidely @ ") && !document.title.includes("Whitstable"), { timeout: 15000 });
  const switched = await page.evaluate(() => ({
    title: document.title,
    h1: document.querySelector("h1")?.textContent?.replace(/\s+/g, " ").trim(),
  }));
  if (!switched.title.includes("Brighton") && !switched.h1?.includes("Brighton")) {
    failures.push(`${viewport.name}: location switch failed ${JSON.stringify(switched)}`);
  }

  report[viewport.name] = { snapshot, consoleErrors, switched };
  await page.close();
}

await writeFile(`${outDir}/report.json`, JSON.stringify({ failures, report }, null, 2));
await browser.close();
if (failures.length) {
  console.error(failures.join("\n"));
  process.exit(1);
}
console.log(JSON.stringify(report, null, 2));
