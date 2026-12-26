import { mkdir, writeFile } from "node:fs/promises";
import { chromium } from "playwright";

const url = process.env.TIDELY_URL || "http://127.0.0.1:3000";
const outDir = process.env.TIDELY_SCREENSHOT_DIR || "/tmp/tidely-schedule";
const viewports = [
  { name: "phone-390", width: 390, height: 844, maxCols: 1 },
  { name: "tablet-768", width: 768, height: 1024, maxCols: 2 },
  { name: "desktop-1280", width: 1280, height: 800, minCols: 4, maxCols: 4 },
  { name: "fold-cover-344", width: 344, height: 882, maxCols: 1 },
  { name: "fold-cover-412", width: 412, height: 915, maxCols: 1 },
  { name: "fold-inner-portrait-880", width: 880, height: 1024, maxCols: 2 },
  { name: "fold-inner-landscape-1024", width: 1024, height: 880, maxCols: 2 },
  { name: "fold-inner-css-708", width: 708, height: 823, maxCols: 2 },
  { name: "width-928", width: 928, height: 1080, maxCols: 2 },
];

await mkdir(outDir, { recursive: true });
const browser = await chromium.launch({
  executablePath: process.env.CHROME_PATH || "/usr/bin/google-chrome",
  args: ["--no-sandbox", "--disable-gpu"],
});

const failures = [];
const report = {};

function expectedCols(viewport) {
  if (viewport.width >= 1100) return 4;
  if (viewport.width <= 420) return 1;
  return 2;
}

for (const viewport of viewports) {
  const page = await browser.newPage({ viewport, deviceScaleFactor: 1 });
  await page.goto(url, { waitUntil: "networkidle" });
  await page.waitForSelector(".schedule-day li", { timeout: 20000 });
  await page.waitForTimeout(250);

  const snapshot = await page.evaluate(() => {
    const grid = document.querySelector(".schedule-grid");
    const days = [...document.querySelectorAll(".schedule-day")];
    const cols = getComputedStyle(grid).gridTemplateColumns.split(" ").filter(Boolean).length;
    const rows = days.flatMap((day) => {
      const dayBox = day.getBoundingClientRect();
      return [...day.querySelectorAll("li")].map((li) => {
        const pill = li.querySelector(".pill");
        const time = li.querySelector(".tide-time") || li.children[1];
        const height = li.querySelector(".tide-height") || li.children[2];
        const timeBox = time.getBoundingClientRect();
        const heightBox = height.getBoundingClientRect();
        const liBox = li.getBoundingClientRect();
        const timeStyle = getComputedStyle(time);
        const heightStyle = getComputedStyle(height);
        const lineHeight = parseFloat(timeStyle.lineHeight) || parseFloat(timeStyle.fontSize) * 1.2;
        return {
          day: day.querySelector("h4")?.textContent ?? "",
          time: time.textContent ?? "",
          height: height.textContent ?? "",
          timeH: timeBox.height,
          heightH: heightBox.height,
          lineHeight,
          timeWraps: timeBox.height > lineHeight * 1.45,
          heightWraps: heightBox.height > lineHeight * 1.45,
          timeNowrap: timeStyle.whiteSpace === "nowrap",
          heightNowrap: heightStyle.whiteSpace === "nowrap",
          rowOverflow: liBox.right > dayBox.right + 1 || liBox.left < dayBox.left - 1,
          sameLine:
            Math.abs(timeBox.top - heightBox.top) < 4 &&
            Math.abs((pill?.getBoundingClientRect().top ?? timeBox.top) - timeBox.top) < 6,
        };
      });
    });
    return {
      cols,
      dayWidths: days.map((day) => Math.round(day.getBoundingClientRect().width)),
      minDayWidth: Math.min(...days.map((day) => day.getBoundingClientRect().width)),
      wrappedTimes: rows.filter((row) => row.timeWraps).length,
      wrappedHeights: rows.filter((row) => row.heightWraps).length,
      overflowRows: rows.filter((row) => row.rowOverflow).length,
      brokenRows: rows.filter((row) => !row.sameLine).length,
      missingNowrap: rows.filter((row) => !row.timeNowrap || !row.heightNowrap).length,
      rows,
    };
  });

  await page.locator(".schedule-panel").screenshot({ path: `${outDir}/${viewport.name}-schedule.png` });
  report[viewport.name] = snapshot;

  const wantCols = expectedCols(viewport);
  if (snapshot.cols !== wantCols) {
    failures.push(`${viewport.name}: expected ${wantCols} columns, got ${snapshot.cols}`);
  }
  if (viewport.minCols && snapshot.cols < viewport.minCols) {
    failures.push(`${viewport.name}: expected at least ${viewport.minCols} columns`);
  }
  if (viewport.maxCols && snapshot.cols > viewport.maxCols) {
    failures.push(`${viewport.name}: expected at most ${viewport.maxCols} columns`);
  }
  if (snapshot.cols === 4 && snapshot.minDayWidth < 220) {
    failures.push(`${viewport.name}: 4-col cards too narrow (${Math.round(snapshot.minDayWidth)}px)`);
  }
  if (snapshot.wrappedTimes) {
    failures.push(`${viewport.name}: ${snapshot.wrappedTimes} tide times wrapped`);
  }
  if (snapshot.wrappedHeights) {
    failures.push(`${viewport.name}: ${snapshot.wrappedHeights} tide heights wrapped`);
  }
  if (snapshot.overflowRows) {
    failures.push(`${viewport.name}: ${snapshot.overflowRows} tide rows overflowed their card`);
  }
  if (snapshot.brokenRows) {
    failures.push(`${viewport.name}: ${snapshot.brokenRows} tide rows were not on one line`);
  }
  if (snapshot.missingNowrap) {
    failures.push(`${viewport.name}: tide time/height missing nowrap`);
  }

  await page.close();
}

await writeFile(`${outDir}/report.json`, JSON.stringify({ failures, report }, null, 2));
await browser.close();

if (failures.length) {
  console.error(failures.join("\n"));
  process.exit(1);
}
console.log("schedule layout checks passed");
console.log(JSON.stringify(report, null, 2));
