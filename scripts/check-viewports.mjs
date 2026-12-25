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
    "h1, h2, h3, h4, p, button, .station-name, .scrub-readout, .summary-value, .menu-location-label",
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
    documentTitle: document.title,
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
    const menuButton = document.querySelector(".menu-btn");
    const standaloneLocation = document.querySelector(".app-header .location-toggle");
    const standaloneUnits = document.querySelector(".app-header .units-toggle");
    const order = [header, chart, schedule, summary, station].map((node) =>
      node ? [...document.querySelectorAll(".app-shell > *")].indexOf(node) : -1,
    );
    const headerBox = header?.getBoundingClientRect();
    const title = document.querySelector("h1");
    return {
      inlinePicker: Boolean(inlinePicker),
      menuButton: Boolean(menuButton),
      standaloneControls: Boolean(standaloneLocation || standaloneUnits),
      titleClipped: Boolean(title && title.scrollWidth > title.clientWidth + 1),
      order,
      headerOverflow: headerBox ? headerBox.right - document.documentElement.clientWidth : 0,
    };
  });

  const metrics = await page.evaluate(overflowMetrics);
  await page.screenshot({ path: `${screenshotDir}/tidely-${viewport.name}.png`, fullPage: true });

  if (layout.inlinePicker) {
    failures.push(`${viewport.name}: inline Select shore card is still on the page`);
  }
  if (!layout.menuButton) {
    failures.push(`${viewport.name}: hamburger menu button is missing`);
  }
  if (layout.standaloneControls) {
    failures.push(`${viewport.name}: standalone location or units controls are still in the banner`);
  }
  if (metrics.title !== "Tidely @ Whitstable") {
    failures.push(`${viewport.name}: expected page title "Tidely @ Whitstable", got "${metrics.title}"`);
  }
  if (metrics.documentTitle !== "Tidely @ Whitstable") {
    failures.push(`${viewport.name}: expected document.title "Tidely @ Whitstable", got "${metrics.documentTitle}"`);
  }
  if (layout.titleClipped) {
    failures.push(`${viewport.name}: Tidely title is truncated`);
  }
  if (layout.order.some((index) => index < 0) || layout.order.some((index, i) => i > 0 && index <= layout.order[i - 1])) {
    failures.push(`${viewport.name}: unexpected section order ${layout.order.join(",")}`);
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

  await page.locator(".menu-btn").click();
  await page.waitForSelector(".menu-dropdown", { timeout: 5000 });
  await page.waitForFunction(() => {
    const dropdown = document.querySelector(".menu-dropdown");
    return Boolean(dropdown && getComputedStyle(dropdown).opacity === "1");
  });
  const menuMetrics = await page.evaluate(overflowMetrics);
  const menu = await page.evaluate(() => {
    const dropdown = document.querySelector(".menu-dropdown");
    const location = document.querySelector(".menu-location-label");
    const units = [...document.querySelectorAll(".unit-seg")].map((button) => button.textContent?.trim());
    const box = dropdown?.getBoundingClientRect();
    return {
      locationLabel: location?.textContent?.trim() ?? "",
      units,
      width: box?.width ?? 0,
      right: box?.right ?? 0,
      left: box?.left ?? 0,
    };
  });
  await page.screenshot({ path: `${screenshotDir}/tidely-${viewport.name}-menu.png`, fullPage: true });

  if (!menu.locationLabel) {
    failures.push(`${viewport.name}: menu location control is missing a label`);
  }
  if (!menu.units.includes("m") || !menu.units.includes("ft")) {
    failures.push(`${viewport.name}: menu is missing m/ft measurement controls`);
  }
  if (menu.width > viewport.width + 1 || menu.left < 0 || menu.right > viewport.width + 1) {
    failures.push(`${viewport.name}: menu dropdown overflows the viewport`);
  }
  if (menuMetrics.overflowX > 1) {
    failures.push(`${viewport.name} menu: horizontal overflow ${menuMetrics.overflowX}px`);
  }

  await page.locator(".menu-location").click();
  await page.waitForSelector("#select-shore-dialog", { timeout: 5000 });
  await page.waitForSelector(".menu-dropdown", { state: "detached", timeout: 5000 });
  const popupMetrics = await page.evaluate(overflowMetrics);
  const popup = await page.evaluate(() => {
    const dialog = document.querySelector("#select-shore-dialog");
    return {
      search: Boolean(document.querySelector("#place-search")),
      useLocation: [...document.querySelectorAll("button")].some((button) => button.textContent === "Use my location"),
      close: Boolean(document.querySelector(".modal-close")),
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
    `${viewport.name} ${viewport.width}x${viewport.height}: overflowX=${metrics.overflowX} location="${menu.locationLabel}" station="${metrics.station}"`,
  );
  await page.close();
}

await browser.close();

if (failures.length) {
  console.error(failures.join("\n"));
  process.exit(1);
}
