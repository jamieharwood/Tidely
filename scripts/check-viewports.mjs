import { chromium } from "playwright";

const url = process.env.TIDELY_URL || "http://127.0.0.1:3000";
const viewports = [
  { name: "desktop", width: 1440, height: 900 },
  { name: "tablet", width: 768, height: 1024 },
  { name: "phone", width: 390, height: 844 },
  { name: "fold-cover-344", width: 344, height: 882 },
  { name: "fold-cover-412", width: 412, height: 915 },
  { name: "fold-inner-portrait", width: 880, height: 1024 },
  { name: "fold-inner-landscape", width: 1024, height: 880 },
];

const browser = await chromium.launch({
  executablePath: process.env.CHROME_PATH || "/usr/bin/google-chrome",
  args: ["--no-sandbox", "--disable-gpu"],
});

const failures = [];

for (const viewport of viewports) {
  const page = await browser.newPage({ viewport });
  await page.goto(url, { waitUntil: "networkidle" });
  await page.waitForSelector(".tide-chart", { timeout: 15000 });
  await page.waitForSelector(".summary-value", { timeout: 15000 });

  const metrics = await page.evaluate(() => {
    const doc = document.documentElement;
    const overflowX = doc.scrollWidth - doc.clientWidth;
    const clipped = [];
    for (const el of document.querySelectorAll("h1, h2, h3, h4, p, button, .station-name, .scrub-readout, .summary-value")) {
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
  });

  const screenshot = `/tmp/tidely-${viewport.name}.png`;
  await page.screenshot({ path: screenshot, fullPage: true });

  if (metrics.overflowX > 1) {
    failures.push(`${viewport.name}: horizontal overflow ${metrics.overflowX}px (${metrics.scrollWidth}>${metrics.clientWidth})`);
  }
  if (metrics.clipped.length) {
    failures.push(`${viewport.name}: clipped ${metrics.clipped.join(" | ")}`);
  }
  console.log(
    `${viewport.name} ${viewport.width}x${viewport.height}: overflowX=${metrics.overflowX} station="${metrics.station}"`,
  );
  await page.close();
}

await browser.close();

if (failures.length) {
  console.error(failures.join("\n"));
  process.exit(1);
}
