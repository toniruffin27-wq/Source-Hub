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

export function safeHttps(raw) {
  let url;
  try { url = new URL(String(raw || "")); } catch (e) { return { ok: false, error: "That address is not a valid https URL." }; }
  if (url.protocol !== "https:" || url.username || url.password || refusedHost(url.hostname)) {
    return { ok: false, error: "That address is refused. Only public https pages are opened." };
  }
  return { ok: true, url: url.href };
}

export function goalFromInbox(inbox) {
  const line = String(inbox || "").split(/\r?\n/)[0].trim();
  if (!line || /^(check|run the check)$/i.test(line)) return { ok: false, error: "No web request in the job." };
  const browse = line.match(/^browse\s+(https:\/\/\S+)/i);
  if (browse) {
    const check = safeHttps(browse[1]);
    if (!check.ok) return check;
    return { ok: true, goal: "Read this page and report what it says.", url: check.url };
  }
  const found = line.match(/https:\/\/\S+/);
  if (found) {
    const check = safeHttps(found[0].replace(/[),.;]+$/, ""));
    if (!check.ok) return { ok: false, error: check.error };
    return { ok: true, goal: line, url: check.url };
  }
  return { ok: true, goal: line, url: "" };
}

function tokens(text) {
  return String(text || "").toLowerCase().match(/[a-z0-9]{4,}/g) || [];
}

function hostOf(href) {
  try { return new URL(href).hostname.toLowerCase(); } catch (e) { return ""; }
}

function searchHost(host) {
  return host === "duckduckgo.com" || host.endsWith(".duckduckgo.com") || host === "google.com" || host.endsWith(".google.com") || host === "www.bing.com";
}

function skipped(text, goal) {
  const low = String(text || "").toLowerCase();
  const want = String(goal || "").toLowerCase();
  const gates = ["sign in", "log in", "login", "register", "create account", "password"];
  for (let i = 0; i < gates.length; i++) {
    if (low.indexOf(gates[i]) >= 0 && want.indexOf(gates[i]) < 0) return true;
  }
  return false;
}

export function chooseLink(goal, links) {
  const words = tokens(goal);
  const usable = [];
  (links || []).forEach(function (link) {
    const href = String(link && link.href || "");
    const text = String(link && link.text || "").trim();
    if (!text || !href.startsWith("https://")) return;
    const host = hostOf(href);
    if (!host || refusedHost(host) || searchHost(host) || skipped(text, goal)) return;
    const hay = new Set(tokens(text + " " + href));
    let score = 0;
    words.forEach(function (word) { if (hay.has(word)) score += 1; });
    usable.push({ text: text.slice(0, 120), href: href, score: score });
  });
  usable.sort(function (a, b) { return b.score - a.score; });
  if (!usable.length) return null;
  if (usable[0].score > 0) return usable[0];
  return usable[0];
}

async function main() {
  const inbox = fs.existsSync("cloud/inbox.txt") ? fs.readFileSync("cloud/inbox.txt", "utf8") : "";
  const plan = goalFromInbox(inbox);
  if (!plan.ok) {
    write("Nothing was done online. " + plan.error);
    return;
  }
  const steps = [];
  const { chromium } = await import("playwright");
  const browser = await chromium.launch({ headless: true });
  let title = "";
  let pageText = "";
  try {
    const page = await browser.newPage();
    page.setDefaultTimeout(20000);
    let address = plan.url || ("https://html.duckduckgo.com/html/?q=" + encodeURIComponent(plan.goal));
    const seen = {};
    for (let step = 0; step < 4; step++) {
      const opened = safeHttps(address);
      if (!opened.ok) { steps.push(opened.error); break; }
      await page.goto(opened.url, { waitUntil: "domcontentloaded", timeout: 25000 });
      seen[opened.url] = true;
      title = await page.title();
      steps.push("Opened " + opened.url);
      if (await page.locator("input[type=password], input[autocomplete=cc-number]").count()) {
        steps.push("Stopped. A sign-in or a card field is in the way, and those are not filled.");
        break;
      }
      const consent = page.getByRole("button", { name: /accept all|i agree|agree|got it/i }).first();
      if (await consent.count()) {
        try { await consent.click({ timeout: 2000 }); steps.push("Closed a consent banner."); } catch (e) {}
      }
      const search = page.locator("input[type=search], input[name=q]").first();
      if (!plan.url && step === 0 && await search.count()) {
        const current = await search.inputValue().catch(function () { return ""; });
        if (!current) {
          await search.fill(plan.goal.slice(0, 180));
          await search.press("Enter");
          steps.push("Searched for the request.");
          await page.waitForTimeout(1200);
          address = page.url();
          continue;
        }
      }
      pageText = await page.locator("body").innerText({ timeout: 8000 }).catch(function () { return ""; });
      const words = tokens(plan.goal);
      const hay = new Set(tokens(pageText));
      const hit = words.filter(function (word) { return hay.has(word); }).length;
      if (step > 0 && words.length && hit / words.length >= 0.4 && !searchHost(hostOf(page.url()))) break;
      const links = await page.locator("a[href]").evaluateAll(function (els) {
        return els.slice(0, 50).map(function (a) { return { text: (a.innerText || "").trim().slice(0, 120), href: a.href }; });
      });
      const pick = chooseLink(plan.goal, links.filter(function (link) { return link.href && !seen[link.href]; }));
      if (!pick) { steps.push("No further public page matched the request."); break; }
      steps.push("Followed " + pick.text);
      address = pick.href;
    }
    if (!pageText) pageText = await page.locator("body").innerText({ timeout: 8000 }).catch(function () { return ""; });
    title = title || await page.title();
  } catch (err) {
    steps.push("Stopped: " + String(err && err.message || err).slice(0, 400));
  } finally {
    await browser.close();
  }
  const body = [
    "Request: " + plan.goal,
    "The cloud computer did this on its own.",
    ""
  ].concat(steps).concat(["", "Title: " + title, "", String(pageText || "").replace(/\n{3,}/g, "\n\n").slice(0, 8000)]);
  write(body.join("\n"));
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch(function (err) {
    write("Stopped: " + String(err && err.message || err).slice(0, 400));
  });
}
