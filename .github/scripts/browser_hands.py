import json, os
from playwright.sync_api import sync_playwright

jid = os.environ.get("JOB_ID") or ("hands-" + os.environ.get("RUN_ID", "0"))
payload = json.loads(os.environ.get("TASK", "{}"))
url = payload.get("url", "https://example.com")
actions = payload.get("actions", [])
log = []
with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    ctx = browser.new_context(accept_downloads=True)
    page = ctx.new_page()
    page.goto(url, wait_until="domcontentloaded", timeout=30000)
    log.append({"type": "goto", "url": page.url, "title": page.title()})
    for act in actions[:20]:
        t = str(act.get("type", "")).lower()
        try:
            if t in ("click", "tap", "touch"):
                if act.get("selector"):
                    page.locator(act["selector"]).first.click(timeout=10000)
                elif act.get("text"):
                    page.get_by_text(act["text"], exact=False).first.click(timeout=10000)
                log.append({"type": t, "ok": True, "url": page.url})
            elif t in ("fill", "type"):
                sel = act.get("selector") or "input,textarea"
                page.locator(sel).first.fill(str(act.get("value") or act.get("text") or ""), timeout=10000)
                log.append({"type": t, "ok": True})
            elif t == "scroll":
                page.mouse.wheel(0, int(act.get("y", 500)))
                log.append({"type": "scroll", "ok": True})
            elif t == "screenshot":
                shot = f"cloud/browser/{jid}.png"
                page.screenshot(path=shot, full_page=False)
                log.append({"type": "screenshot", "path": shot, "ok": True})
        except Exception as e:
            log.append({"type": t, "ok": False, "error": str(e)})
    out = {"jobId": jid, "finalUrl": page.url, "title": page.title(), "actions": log}
    with open(f"cloud/browser/{jid}.json", "w") as f:
        json.dump(out, f, indent=2)
    browser.close()
print("Browser hands completed:", jid)
