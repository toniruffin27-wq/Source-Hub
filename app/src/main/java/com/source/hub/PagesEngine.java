package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Interactive Pages & Library Engine:
 * Rich formatted reports, sortable/filterable tables, interactive tabs/action buttons,
 * OpenStreetMap/Leaflet interactive maps, Live Refresh vs Saved Snapshot toggle,
 * inline targeted comments/edits, and Slide Deck HTML/Markdown export.
 */
public final class PagesEngine {

    public static final class PageItem {
        public final String id;
        public String title;
        public String html;
        public boolean liveMode;
        public final List<String> comments = new ArrayList<>();
        public long updatedAt;

        public PageItem(String id, String title, String html, boolean liveMode, long updatedAt) {
            this.id = id;
            this.title = title;
            this.html = html;
            this.liveMode = liveMode;
            this.updatedAt = updatedAt;
        }
    }

    private final File file;

    public PagesEngine(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "pages-library.json");
    }

    public synchronized PageItem createOrUpdate(String id, String title, String html, boolean liveMode) {
        List<PageItem> all = list();
        String safeId = (id == null || id.trim().isEmpty()) ? ("page-" + System.currentTimeMillis()) : id.trim();
        PageItem target = null;
        for (PageItem p : all) {
            if (p.id.equals(safeId)) {
                target = p;
                break;
            }
        }
        if (target == null) {
            target = new PageItem(safeId, title, html, liveMode, System.currentTimeMillis());
            all.add(0, target);
        } else {
            target.title = title;
            target.html = html;
            target.liveMode = liveMode;
            target.updatedAt = System.currentTimeMillis();
        }
        save(all);
        return target;
    }

    public synchronized boolean addComment(String pageId, String comment) {
        List<PageItem> all = list();
        for (PageItem p : all) {
            if (p.id.equals(pageId)) {
                p.comments.add(comment);
                p.updatedAt = System.currentTimeMillis();
                save(all);
                return true;
            }
        }
        return false;
    }

    public synchronized boolean toggleLiveMode(String pageId) {
        List<PageItem> all = list();
        for (PageItem p : all) {
            if (p.id.equals(pageId)) {
                p.liveMode = !p.liveMode;
                save(all);
                return p.liveMode;
            }
        }
        return false;
    }

    public synchronized List<PageItem> list() {
        List<PageItem> out = new ArrayList<>();
        if (!file.isFile()) return out;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[(int) Math.min(file.length(), 500_000)];
            int n = in.read(buf);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(buf, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                PageItem p = new PageItem(o.optString("id"), o.optString("title"), o.optString("html"),
                        o.optBoolean("liveMode", true), o.optLong("updatedAt", 0));
                JSONArray c = o.optJSONArray("comments");
                if (c != null) for (int j = 0; j < c.length(); j++) p.comments.add(c.optString(j));
                out.add(p);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static String buildInteractivePageHtml(String title, String summary, String[][] tableRows, double mapLat, double mapLon) {
        StringBuilder rows = new StringBuilder();
        if (tableRows != null) {
            for (String[] r : tableRows) {
                rows.append("<tr>");
                for (String cell : r) rows.append("<td>").append(escape(cell)).append("</td>");
                rows.append("</tr>");
            }
        }
        return "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{font-family:Georgia,serif;margin:0;padding:18px;background:linear-gradient(180deg,#D6B874 0%,#DFC68E 22%,#E7BF9C 42%,#DC9E74 62%,#C97B50 82%,#AE5B35 100%);color:#0E1A33;min-height:100vh;}"
                + ".card{background:rgba(250,247,242,0.92);border:1.5px solid #D49B2A;border-radius:20px;padding:18px;margin-bottom:14px;box-shadow:0 8px 24px rgba(13,43,107,0.12);}"
                + "table{width:100%;border-collapse:collapse;margin-top:8px;}th,td{padding:8px 10px;border-bottom:1px solid #E8B949;text-align:left;}"
                + "button{background:linear-gradient(135deg,#A47620,#7D5512);color:#fff;border:1.5px solid #E8B949;border-radius:999px;padding:9px 16px;font-weight:600;margin-right:8px;cursor:pointer;}"
                + "input{border:1.5px solid #D49B2A;border-radius:14px;padding:8px 12px;width:60%;}</style></head><body>"
                + "<div class='card'><h1>" + escape(title) + "</h1><p>" + escape(summary) + "</p>"
                + "<button onclick=\"if(window.SourceHubPageBridge)SourceHubPageBridge.triggerAction('refresh')\">Live Refresh</button>"
                + "<button onclick=\"if(window.SourceHubPageBridge)SourceHubPageBridge.triggerAction('publish')\">Publish Public URL</button>"
                + "<button onclick=\"window.print()\">Export PDF</button></div>"
                + "<div class='card'><h3>Interactive Data Table</h3><input id='f' placeholder='Filter rows...' oninput=\"for(let r of document.querySelectorAll('#t tr'))r.style.display=r.innerText.toLowerCase().includes(this.value.toLowerCase())?'':'none'\"/>"
                + "<table id='t'>" + rows + "</table></div>"
                + "<div class='card'><h3>Interactive Map (" + mapLat + ", " + mapLon + ")</h3>"
                + "<iframe width='100%' height='240' style='border:1.5px solid #D49B2A;border-radius:14px' src='https://www.openstreetmap.org/export/embed.html?bbox="
                + (mapLon - 0.05) + "%2C" + (mapLat - 0.05) + "%2C" + (mapLon + 0.05) + "%2C" + (mapLat + 0.05) + "&layer=mapnik'></iframe></div>"
                + "</body></html>";
    }

    public static String exportSlideDeckHtml(String title, List<String> slides) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><html><head><meta charset='utf-8'><title>").append(escape(title))
                .append("</title><style>body{font-family:Georgia,serif;background:linear-gradient(180deg,#BEE4FA 0%,#FAF7F2 18%,#FFE5D4 100%);color:#231C14;margin:0;padding:24px;}"
                        + ".slide{background:linear-gradient(155deg,#FAF7F2,#F5E1B8,#FFAD7A);color:#0E1A33;border:2px solid #D49B2A;border-radius:22px;padding:32px;margin-bottom:20px;page-break-after:always;}</style></head><body>");
        int i = 1;
        for (String s : slides) {
            sb.append("<section class='slide'><h2>Slide ").append(i++).append(" — ").append(escape(title))
                    .append("</h2><p>").append(escape(s)).append("</p></section>");
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    private void save(List<PageItem> items) {
        try {
            JSONArray arr = new JSONArray();
            for (PageItem p : items) {
                JSONArray c = new JSONArray();
                for (String cm : p.comments) c.put(cm);
                arr.put(new JSONObject()
                        .put("id", p.id)
                        .put("title", p.title)
                        .put("html", p.html)
                        .put("liveMode", p.liveMode)
                        .put("comments", c)
                        .put("updatedAt", p.updatedAt));
            }
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
