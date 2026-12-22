import { mkdir } from "node:fs/promises";
import { chromium } from "playwright";

const url = process.env.TIDELY_URL || "http://127.0.0.1:3000";
const screenshotDir = process.env.TIDELY_SCREENSHOT_DIR || "/tmp/tidely-viewports";
const viewports = [
  { name: "desktop", width: 1440, height: 900 },
  { name: "tablet", width: 768, height: 1024 },
  { name: "phone", width: 390, height: 844 },
  { name: "fold-cover-344", width: 344, height: 882 },
  { name: "fold-cover-412", width: 412, height: 915 },
  { name: "fold-inner-portrait", width: 880, height: 1024 },
  { name: "fold-inner-landscape", width: 1024, height: 880 },
];

await mkdir(screenshotDir, { recursive: true });

const browser = await chromium.launch({
  executablePath: process.env.CHROME_PATH || "/usr/bin/google-chrome",
  args: ["--no-sandbox", "--disable-gpu"],
});

const failures = [];

function overflowMetrics() {
  const doc = document.documentElement;
  const overflowX = doc.scrollWidth - doc.clientWidth;
  const clipped = [];
  for (const el of document.querySelectorAll(
    "h1, h2, h3, h4, p, button, .station-name, .scrub-readout, .summary-value, .location-toggle-label",
  )) {
    const style = getComputedStyle(el);
    if (style.display === "none" || style.visibility === "hidden") continue;
    if (el.scrollWidth > el.clientWidth + 1 && style.overflow !== "visible" && style.textOverflow !== "ellipsis") {
      clipped.push(`${el.tagName}.${el.className}: ${el.textContent?.slice(0, 40)}`);
    }
  }
  return {
    overflowX,
    scrollWidth: doc.scrollWidth,
    clientWidth: doc.clientWidth,
    clipped,
    title: document.querySelector("h1")?.textContent,
    station: document.querySelector(".station-name")?.textContent,
  };
}

for (const viewport of viewports) {
  const page = await browser.newPage({ viewport });
  await page.goto(url, { waitUntil: "networkidle" });
  await page.waitForSelector(".tide-chart", { timeout: 15000 });
  await page.waitForSelector(".summary-value", { timeout: 15000 });

  const layout = await page.evaluate(() => {
    const header = document.querySelector(".app-header");
    const chart = document.querySelector(".chart-panel");
    const schedule = document.querySelector(".schedule-panel");
    const summary = document.querySelector(".summary-grid");
    const station = document.querySelector(".station-banner");
    const inlinePicker = document.querySelector(".location-panel");
    const locationButton = document.querySelector(".location-toggle");
    const unitsButton = document.querySelector(".units-toggle");
    const order = [header, chart, schedule, summary, station].map((node) =>
      node ? [...document.querySelectorAll(".app-shell > *")].indexOf(node) : -1,
    );
    const headerBox = header?.getBoundingClientRect();
    const locationBox = locationButton?.getBoundingClientRect();
    const unitsBox = unitsButton?.getBoundingClientRect();
    const title = document.querySelector("h1");
    return {
      inlinePicker: Boolean(inlinePicker),
      locationLabel: locationButton?.textContent?.trim() ?? "",
      titleClipped: Boolean(title && title.scrollWidth > title.clientWidth + 1),
      order,
      headerOverflow: headerBox ? headerBox.right - document.documentElement.clientWidth : 0,
      buttonsAligned:
        locationBox && unitsBox
          ? Math.abs(locationBox.top - unitsBox.top) <= 2 && locationBox.right <= unitsBox.left + 1
          : false,
    };
  });

  const metrics = await page.evaluate(overflowMetrics);
  await page.screenshot({ path: `${screenshotDir}/tidely-${viewport.name}.png`, fullPage: true });

  if (layout.inlinePicker) {
    failures.push(`${viewport.name}: inline Select shore card is still on the page`);
  }
  if (!layout.locationLabel) {
    failures.push(`${viewport.name}: location button is missing a label`);
  }
  if (layout.titleClipped) {
    failures.push(`${viewport.name}: Tidely title is truncated`);
  }
  if (layout.order.some((index) => index < 0) || layout.order.some((index, i) => i > 0 && index <= layout.order[i - 1])) {
    failures.push(`${viewport.name}: unexpected section order ${layout.order.join(",")}`);
  }
  if (!layout.buttonsAligned) {
    failures.push(`${viewport.name}: location button is not aligned next to the units toggle`);
  }
  if (layout.headerOverflow > 1) {
    failures.push(`${viewport.name}: banner overflows by ${layout.headerOverflow}px`);
  }
  if (metrics.overflowX > 1) {
    failures.push(`${viewport.name}: horizontal overflow ${metrics.overflowX}px (${metrics.scrollWidth}>${metrics.clientWidth})`);
  }
  if (metrics.clipped.length) {
    failures.push(`${viewport.name}: clipped ${metrics.clipped.join(" | ")}`);
  }

  await page.locator(".location-toggle").click();
  await page.waitForSelector("#select-shore-dialog", { timeout: 5000 });
  const popupMetrics = await page.evaluate(overflowMetrics);
  const popup = await page.evaluate(() => {
    const dialog = document.querySelector("#select-shore-dialog");
    return {
      search: Boolean(document.querySelector("#place-search")),
      useLocation: [...document.querySelectorAll("button")].some((button) => button.textContent === "Use my location"),
      close: Boolean(document.querySelector(".modal-close")),
      recents: Boolean(document.querySelector(".recents, .recent-chips, .location-modal")),
      dialogWidth: dialog?.getBoundingClientRect().width ?? 0,
    };
  });
  await page.screenshot({ path: `${screenshotDir}/tidely-${viewport.name}-popup.png`, fullPage: true });

  if (!popup.search || !popup.useLocation || !popup.close) {
    failures.push(`${viewport.name}: popup is missing required Select shore controls`);
  }
  if (popup.dialogWidth > viewport.width + 1) {
    failures.push(`${viewport.name}: popup wider than viewport (${popup.dialogWidth}>${viewport.width})`);
  }
  if (popupMetrics.overflowX > 1) {
    failures.push(`${viewport.name} popup: horizontal overflow ${popupMetrics.overflowX}px`);
  }

  await page.keyboard.press("Escape");
  await page.waitForSelector("#select-shore-dialog", { state: "detached", timeout: 5000 });

  console.log(
    `${viewport.name} ${viewport.width}x${viewport.height}: overflowX=${metrics.overflowX} location="${layout.locationLabel}" station="${metrics.station}"`,
  );
  await page.close();
}

await browser.close();

if (failures.length) {
  console.error(failures.join("\n"));
  process.exit(1);
}
