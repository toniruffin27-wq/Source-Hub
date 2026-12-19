import fs from "node:fs";
import { pathToFileURL } from "node:url";

function write(text) {
  fs.mkdirSync("cloud", { recursive: true });
  const body = String(text || "");
  fs.writeFileSync("cloud/outbox.txt", body.endsWith("\n") ? body : body + "\n");
}

function refusedHost(hostname) {
  const host = String(hostname || "").toLowerCase().replace(/\.+$/, "");
  if (!host || host === "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true;
  if (host === "0.0.0.0" || host === "::1" || host === "[::1]") return true;
  const match = host.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (!match) return false;
  const n = [1, 2, 3, 4].map(function (i) { return Number(match[i]); });
  if (n.some(function (x) { return x > 255; })) return true;
  if (n[0] === 10 || n[0] === 127 || n[0] === 0) return true;
  if (n[0] === 169 && n[1] === 254) return true;
  if (n[0] === 172 && n[1] >= 16 && n[1] <= 31) return true;
  if (n[0] === 192 && n[1] === 168) return true;
  if (n[0] === 100 && n[1] >= 64 && n[1] <= 127) return true;
  return false;
}

export function planBrowse(inbox) {
  const line = String(inbox || "").split(/\r?\n/)[0].trim();
  const match = line.match(/^browse\s+(https:\/\/\S+?)(?:\s+click\s+(.+))?$/i);
  if (!match) return { ok: false, error: "Say browse, then a public https address. You can add click and the words on the button." };
  let url;
  try { url = new URL(match[1]); } catch (e) { return { ok: false, error: "That address is not a valid https URL." }; }
  if (url.protocol !== "https:" || url.username || url.password || refusedHost(url.hostname)) {
    return { ok: false, error: "That address is refused. Browse only opens public https pages." };
  }
  return { ok: true, url: url.href, click: (match[2] || "").trim().slice(0, 80) };
}

async function main() {
  const inbox = fs.existsSync("cloud/inbox.txt") ? fs.readFileSync("cloud/inbox.txt", "utf8") : "";
  const plan = planBrowse(inbox);
  if (!plan.ok) {
    write("Browse did not run. " + plan.error);
    return;
  }
  const lines = [];
  lines.push("Browse ran at " + new Date().toISOString());
  lines.push("URL: " + plan.url);
  const { chromium } = await import("playwright");
  const browser = await chromium.launch({ headless: true });
  try {
    const page = await browser.newPage();
    page.setDefaultTimeout(20000);
    await page.goto(plan.url, { waitUntil: "domcontentloaded", timeout: 25000 });
    lines.push("Title: " + await page.title());
    if (plan.click) {
      const loc = page.getByText(plan.click, { exact: false }).first();
      if (await loc.count() < 1) lines.push("Click: not found: " + plan.click);
      else {
        await loc.click({ timeout: 8000 });
        lines.push("Click: " + plan.click);
        await page.waitForTimeout(1000);
      }
    }
    const text = await page.locator("body").innerText({ timeout: 8000 });
    lines.push("");
    lines.push(String(text || "").replace(/\n{3,}/g, "\n\n").slice(0, 8000));
  } catch (err) {
    lines.push("Browse stopped: " + String(err && err.message || err).slice(0, 500));
  } finally {
    await browser.close();
  }
  write(lines.join("\n"));
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch(function (err) {
    write("Browse stopped: " + String(err && err.message || err).slice(0, 500));
  });
}
