package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v2.1.5: Live Web Search & Verified Inline Web Image Pipeline for BOTH Live Call (/ai/voice-turn)
 * and regular chat (/ai/chat).
 */
public final class WebSearchAndImageClient {

    public static final String USER_AGENT =
            "SourceHub/2.1.5 (https://github.com/toniruffin27-wq/Source-Hub)";

    private static final Pattern IMAGE_QUERY_PATTERN = Pattern.compile(
            "(?i)(?:give me|get me|get|show me|show|find me|find|fetch me|fetch|pull up|bring up|"
                    + "grab me|grab|send me|send|look up|search(?:\\s+the\\s+web)?\\s+for|"
                    + "generate|create|draw|make me|make)\\s+"
                    + "(?:a\\s+|an\\s+|me\\s+a\\s+|me\\s+an\\s+|some\\s+)?"
                    + "(?:nice\\s+|cool\\s+|real\\s+|pretty\\s+|beautiful\\s+|good\\s+|hd\\s+|4k\\s+)?"
                    + "(?:picture|pictures|image|images|photo|photos|photograph|pic|pics|wallpaper|illustration|snapshot)s?"
                    + "(?:\\s+(?:of|showing|about|for))?\\s+([^.!?;\\n]{2,90})"
    );

    private static final Pattern DIRECT_IMAGE_PREFIX = Pattern.compile(
            "(?i)^(?:a\\s+|an\\s+)?(?:picture|image|photo|pic|wallpaper)\\s+of\\s+([^.!?;\\n]{2,90})"
    );

    private static final Pattern GENERATE_ART_INTENT = Pattern.compile(
            "(?i)\\b(?:generate|create|draw|paint|render|design)\\b"
    );

    private static final Pattern WEB_SEARCH_EXPLICIT = Pattern.compile(
            "(?i)(?:search\\s+(?:the\\s+)?(?:web|internet|online)|web\\s+search|browse\\s+the\\s+web|"
                    + "google|look\\s+up|find\\s+(?:out\\s+)?(?:on\\s+the\\s+web|online)|check\\s+online|"
                    + "search\\s+online|search\\s+for)\\s+(?:for\\s+|about\\s+)?([^.!?;\\n]{2,140})"
    );

    private static final Pattern WEB_SEARCH_FRESH = Pattern.compile(
            "(?i)^(?:can you\\s+|please\\s+)?(?:what(?:'s| is| are)\\s+(?:the\\s+)?(?:latest|current|today(?:'s)?|newest|live|recent|weather|price|score|news)|"
                    + "latest\\s+news|current\\s+price|weather\\s+in|who\\s+won|what\\s+happened)\\b.*"
    );

    private WebSearchAndImageClient() {}

    public static final class ImageResult {
        public final boolean ok;
        public final String query;
        public final String title;
        public final String imageUrl;
        public final String sourceUrl;
        public final String sourceName;
        public final String mimeType;
        public final String error;

        public ImageResult(boolean ok, String query, String title, String imageUrl,
                           String sourceUrl, String sourceName, String mimeType, String error) {
            this.ok = ok;
            this.query = query == null ? "" : query;
            this.title = title == null ? "" : title;
            this.imageUrl = imageUrl == null ? "" : imageUrl;
            this.sourceUrl = sourceUrl == null ? "" : sourceUrl;
            this.sourceName = sourceName == null ? "" : sourceName;
            this.mimeType = mimeType == null ? "" : mimeType;
            this.error = error == null ? "" : error;
        }

        public static ImageResult failure(String query, String error) {
            return new ImageResult(false, query, "", "", "", "", "", error);
        }
    }

    /** Extract a clean image search query from natural speech or text, or "" if not an image request. */
    public static String extractImageQuery(String text) {
        if (text == null || text.trim().isEmpty()) return "";
        String t = text.trim();
        Matcher m = IMAGE_QUERY_PATTERN.matcher(t);
        if (m.find()) {
            return cleanQueryPhrase(m.group(1));
        }
        Matcher m2 = DIRECT_IMAGE_PREFIX.matcher(t);
        if (m2.find()) {
            return cleanQueryPhrase(m2.group(1));
        }
        return "";
    }

    /** True if the user explicitly asked to generate/draw art rather than search the web for a real photo. */
    public static boolean prefersAiGeneratedImage(String text) {
        if (text == null) return false;
        String low = text.toLowerCase(Locale.US);
        if (low.contains("search the web") || low.contains("from the web") || low.contains("online")) {
            return false;
        }
        return GENERATE_ART_INTENT.matcher(low).find();
    }

    /** Extract a live web search query from natural speech or text, or "" if not a web search request. */
    public static String extractWebSearchQuery(String text) {
        if (text == null || text.trim().isEmpty()) return "";
        if (!extractImageQuery(text).isEmpty()) return "";
        String t = text.trim();
        Matcher m = WEB_SEARCH_EXPLICIT.matcher(t);
        if (m.find()) {
            return cleanQueryPhrase(m.group(1));
        }
        if (WEB_SEARCH_FRESH.matcher(t).matches()) {
            return cleanQueryPhrase(t.replaceFirst("(?i)^(?:can you\\s+|please\\s+)", ""));
        }
        return "";
    }

    public static String cleanQueryPhrase(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        s = s.replaceAll("(?i)\\s+(?:please|thanks|thank you|for me|from the web|on the web|online|right now)$", "").trim();
        s = s.replaceAll("[?!.,]+$", "").trim();
        return s;
    }

    public static String normalizeSearchTerm(String raw) {
        String s = cleanQueryPhrase(raw);
        s = s.replaceAll("(?i)^(?:the|a|an)\\s+", "").trim();
        return s;
    }

    /**
     * Live web image fetch pipeline:
     * 1. Openverse (Creative Commons photos, reliable thumbnails + direct JPEG/WebP/PNG)
     * 2. Wikimedia Commons File search (real photographs, skips SVG/audio/video)
     * 3. Wikipedia exact-title pageimages (e.g. "sunset" -> Sunset article hero photo)
     * 4. Wikipedia search pageimages (broad fallback)
     */
    public static ImageResult fetchWebImage(String rawQuery) {
        String query = normalizeSearchTerm(rawQuery);
        if (query.isEmpty()) return ImageResult.failure("", "Empty image query");

        ImageResult r = fetchFromOpenverse(query);
        if (r.ok) return r;

        r = fetchFromWikimediaCommons(query);
        if (r.ok) return r;

        r = fetchFromWikipediaExactTitle(query);
        if (r.ok) return r;

        r = fetchFromWikipediaSearch(query);
        if (r.ok) return r;

        return ImageResult.failure(query, "No downloadable web image found for \"" + query + "\"");
    }

    private static ImageResult fetchFromOpenverse(String query) {
        try {
            String enc = URLEncoder.encode(query, "UTF-8");
            String body = httpGet("https://api.openverse.org/v1/images/?q=" + enc + "&page_size=6", 5500, 8000);
            if (body != null && !body.isEmpty()) {
                return parseOpenverseImageJson(query, body);
            }
        } catch (Exception ignored) {}
        return ImageResult.failure(query, "Openverse unavailable");
    }

    private static ImageResult fetchFromWikimediaCommons(String query) {
        try {
            String enc = URLEncoder.encode(query, "UTF-8");
            String url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search"
                    + "&gsrnamespace=6&gsrsearch=" + enc
                    + "&gsrlimit=6&prop=imageinfo&iiprop=url%7Cmime%7Csize&iiurlwidth=1024&format=json";
            String body = httpGet(url, 5500, 8000);
            if (body != null && !body.isEmpty()) {
                return parseWikimediaCommonsImageJson(query, body);
            }
        } catch (Exception ignored) {}
        return ImageResult.failure(query, "Wikimedia Commons unavailable");
    }

    private static ImageResult fetchFromWikipediaExactTitle(String query) {
        try {
            String enc = URLEncoder.encode(query, "UTF-8");
            String url = "https://en.wikipedia.org/w/api.php?action=query&format=json&redirects=1"
                    + "&titles=" + enc + "&prop=pageimages&piprop=thumbnail%7Coriginal&pithumbsize=1024";
            String body = httpGet(url, 5000, 7500);
            if (body != null && !body.isEmpty()) {
                return parseWikipediaPageImageJson(query, body, "Wikipedia");
            }
        } catch (Exception ignored) {}
        return ImageResult.failure(query, "Wikipedia exact title unavailable");
    }

    private static ImageResult fetchFromWikipediaSearch(String query) {
        try {
            String enc = URLEncoder.encode(query, "UTF-8");
            String url = "https://en.wikipedia.org/w/api.php?action=query&format=json&prop=pageimages"
                    + "&generator=search&gsrsearch=" + enc + "&gsrlimit=5&piprop=thumbnail%7Coriginal&pithumbsize=1024";
            String body = httpGet(url, 5000, 7500);
            if (body != null && !body.isEmpty()) {
                return parseWikipediaPageImageJson(query, body, "Wikipedia");
            }
        } catch (Exception ignored) {}
        return ImageResult.failure(query, "Wikipedia search unavailable");
    }

    public static ImageResult parseOpenverseImageJson(String query, String jsonStr) {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return ImageResult.failure(query, "Empty Openverse JSON");
        try {
            JSONObject root = new JSONObject(jsonStr);
            JSONArray results = root.optJSONArray("results");
            if (results == null || results.length() == 0) return ImageResult.failure(query, "No Openverse results");
            ImageResult fallback = null;
            for (int i = 0; i < results.length(); i++) {
                JSONObject item = results.optJSONObject(i);
                if (item == null) continue;
                String title = item.optString("title", query).trim();
                String thumb = item.optString("thumbnail", "").trim();
                String direct = item.optString("url", "").trim();
                String srcUrl = item.optString("foreign_landing_url", direct).trim();
                String picked = !thumb.isEmpty() ? thumb : direct;
                if (picked.isEmpty()) continue;
                String lowUrl = direct.toLowerCase(Locale.US);
                if (lowUrl.endsWith(".svg")) continue;
                ImageResult candidate = new ImageResult(true, query, title.isEmpty() ? query : title,
                        picked, srcUrl, "Openverse", "image/webp", "");
                String lowTitle = title.toLowerCase(Locale.US);
                if (!lowTitle.contains("mosaic") && !lowTitle.contains("logo") && !lowTitle.contains("icon")) {
                    return candidate;
                }
                if (fallback == null) fallback = candidate;
            }
            if (fallback != null) return fallback;
        } catch (Exception e) {
            return ImageResult.failure(query, e.getMessage());
        }
        return ImageResult.failure(query, "No suitable Openverse image");
    }

    public static ImageResult parseWikimediaCommonsImageJson(String query, String jsonStr) {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return ImageResult.failure(query, "Empty Wikimedia JSON");
        try {
            JSONObject root = new JSONObject(jsonStr);
            JSONObject qObj = root.optJSONObject("query");
            JSONObject pages = qObj != null ? qObj.optJSONObject("pages") : null;
            if (pages == null) return ImageResult.failure(query, "No Wikimedia pages");
            JSONArray names = pages.names();
            if (names == null) return ImageResult.failure(query, "No Wikimedia page keys");
            for (int i = 0; i < names.length(); i++) {
                JSONObject p = pages.optJSONObject(names.optString(i, ""));
                if (p == null) continue;
                JSONArray iiArr = p.optJSONArray("imageinfo");
                if (iiArr == null || iiArr.length() == 0) continue;
                JSONObject ii = iiArr.optJSONObject(0);
                if (ii == null) continue;
                String mime = ii.optString("mime", "").toLowerCase(Locale.US);
                String imgUrl = ii.optString("thumburl", "").trim();
                if (imgUrl.isEmpty()) imgUrl = ii.optString("url", "").trim();
                if (imgUrl.isEmpty()) continue;
                boolean okMime = mime.isEmpty() || mime.equals("image/jpeg") || mime.equals("image/png") || mime.equals("image/webp");
                if (!okMime) continue;
                if (imgUrl.toLowerCase(Locale.US).endsWith(".svg")) continue;
                String title = p.optString("title", query).replaceFirst("(?i)^File:", "").trim();
                String descUrl = ii.optString("descriptionurl", imgUrl);
                return new ImageResult(true, query, title.isEmpty() ? query : title,
                        imgUrl, descUrl, "Wikimedia Commons", mime.isEmpty() ? "image/jpeg" : mime, "");
            }
        } catch (Exception e) {
            return ImageResult.failure(query, e.getMessage());
        }
        return ImageResult.failure(query, "No suitable Wikimedia image");
    }

    public static ImageResult parseWikipediaPageImageJson(String query, String jsonStr, String sourceName) {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return ImageResult.failure(query, "Empty Wikipedia JSON");
        try {
            JSONObject root = new JSONObject(jsonStr);
            JSONObject qObj = root.optJSONObject("query");
            JSONObject pages = qObj != null ? qObj.optJSONObject("pages") : null;
            if (pages == null) return ImageResult.failure(query, "No Wikipedia pages");
            JSONArray names = pages.names();
            if (names == null) return ImageResult.failure(query, "No Wikipedia page keys");
            ImageResult fallback = null;
            for (int i = 0; i < names.length(); i++) {
                JSONObject p = pages.optJSONObject(names.optString(i, ""));
                if (p == null) continue;
                JSONObject thumb = p.optJSONObject("thumbnail");
                JSONObject orig = p.optJSONObject("original");
                String imgUrl = (thumb != null && thumb.has("source")) ? thumb.optString("source", "").trim()
                        : (orig != null && orig.has("source") ? orig.optString("source", "").trim() : "");
                if (imgUrl.isEmpty()) continue;
                String lowUrl = imgUrl.toLowerCase(Locale.US);
                if (lowUrl.endsWith(".svg")) continue;
                String title = p.optString("title", query).trim();
                String pageUrl = "https://en.wikipedia.org/wiki/" + title.replace(" ", "_");
                ImageResult candidate = new ImageResult(true, query, title.isEmpty() ? query : title,
                        imgUrl, pageUrl, sourceName, "image/jpeg", "");
                if (!lowUrl.contains("logo") && !lowUrl.contains("icon")) {
                    return candidate;
                }
                if (fallback == null) fallback = candidate;
            }
            if (fallback != null) return fallback;
        } catch (Exception e) {
            return ImageResult.failure(query, e.getMessage());
        }
        return ImageResult.failure(query, "No Wikipedia page image");
    }

    /**
     * Live general web search combining DuckDuckGo Instant Answer + Wikipedia Search +
     * optional Cloudflare Bridge /web/fetch fallback.
     */
    public static List<LiveReasoningEngine.SearchSource> searchWeb(String rawQuery,
                                                                   String bridgeUrl,
                                                                   String bridgeSecret,
                                                                   int maxResults) {
        List<LiveReasoningEngine.SearchSource> out = new ArrayList<>();
        String query = normalizeSearchTerm(rawQuery);
        if (query.isEmpty()) return out;
        int limit = Math.max(1, Math.min(8, maxResults));

        // 1. DuckDuckGo Instant Answer
        try {
            String enc = URLEncoder.encode(query, "UTF-8");
            String ddg = httpGet("https://api.duckduckgo.com/?q=" + enc + "&format=json&no_html=1&skip_disambig=1", 4500, 6000);
            if (ddg != null && !ddg.isEmpty()) {
                out.addAll(parseDuckDuckGoJson(ddg, Math.min(3, limit)));
            }
        } catch (Exception ignored) {}

        // 2. Wikipedia Search
        if (out.size() < limit) {
            List<LiveReasoningEngine.SearchSource> wiki = LiveReasoningEngine.runLiveDeepSearch(query, limit - out.size());
            out.addAll(wiki);
        }

        // 3. Bridge /web/fetch fallback (DuckDuckGo Lite) if still empty and bridge is configured
        if (out.isEmpty() && bridgeUrl != null && !bridgeUrl.trim().isEmpty()) {
            try {
                String enc = URLEncoder.encode(query, "UTF-8");
                BridgeWebClient.FetchResult fr = new BridgeWebClient(bridgeUrl, bridgeSecret)
                        .fetchUrl("https://lite.duckduckgo.com/lite/?q=" + enc, 9000, true);
                if (fr.ok && !fr.text.isEmpty()) {
                    String snippet = fr.text.length() > 900 ? fr.text.substring(0, 900) + "..." : fr.text;
                    out.add(new LiveReasoningEngine.SearchSource(
                            fr.title.isEmpty() ? ("Web search: " + query) : fr.title,
                            fr.finalUrl.isEmpty() ? ("https://lite.duckduckgo.com/lite/?q=" + enc) : fr.finalUrl,
                            snippet));
                }
            } catch (Exception ignored) {}
        }

        return out.size() > limit ? out.subList(0, limit) : out;
    }

    public static List<LiveReasoningEngine.SearchSource> parseDuckDuckGoJson(String jsonStr, int maxItems) {
        List<LiveReasoningEngine.SearchSource> out = new ArrayList<>();
        if (jsonStr == null || jsonStr.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(jsonStr);
            String abs = root.optString("AbstractText", "").trim();
            String absUrl = root.optString("AbstractURL", "").trim();
            String heading = root.optString("Heading", "").trim();
            if (!abs.isEmpty()) {
                out.add(new LiveReasoningEngine.SearchSource(
                        heading.isEmpty() ? "DuckDuckGo Instant Answer" : heading,
                        absUrl,
                        abs));
            }
            JSONArray related = root.optJSONArray("RelatedTopics");
            if (related != null) {
                for (int i = 0; i < related.length() && out.size() < maxItems; i++) {
                    JSONObject item = related.optJSONObject(i);
                    if (item == null) continue;
                    String txt = item.optString("Text", "").trim();
                    String url = item.optString("FirstURL", "").trim();
                    if (!txt.isEmpty()) {
                        out.add(new LiveReasoningEngine.SearchSource(
                                txt.length() > 64 ? txt.substring(0, 64) + "..." : txt,
                                url,
                                txt));
                    }
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** Unified Live Voice system prompt so Eve knows all real SourceHub tools and never refuses web/image requests. */
    public static String buildLiveVoiceSystemPrompt(String botName, String languageTag) {
        String name = (botName == null || botName.trim().isEmpty()) ? "Eve" : botName.trim();
        String langName = VoiceProsody.languageNameForTag(languageTag);
        return "You are " + name + ", Kate's warm, sharp executive voice partner inside her SourceHub app on her Samsung Galaxy Tab S11. "
                + "You HAVE live web search, live web image fetching (images are rendered directly inline inside Kate's chat bubbles), "
                + "Studio, Kokoro, and Google Cloud voices, local Termux and Ollama models, encrypted Vault, Pages, Routines, Skills, Browser Hands, and Connectors. "
                + "NEVER claim you cannot browse the web, search the web, or fetch and show images. "
                + "When SourceHub includes [SourceHub Live Web Image Result] or [SourceHub Live Web Search Results] in the user message, "
                + "treat those as already fetched live right now and respond directly using them. "
                + "Speak naturally and concisely in " + langName + " with zero markdown or raw URLs.";
    }

    /** Build the enriched user prompt sent to /ai/voice-turn after fetching a live web image. */
    public static String buildVoiceImagePrompt(String userText, ImageResult img) {
        if (img == null || !img.ok) return userText == null ? "" : userText.trim();
        return (userText == null ? "" : userText.trim())
                + "\n\n[SourceHub Live Web Image Result — ALREADY FETCHED AND DISPLAYED INLINE IN KATE'S CHAT]:\n"
                + "Title: " + img.title + "\n"
                + "Source: " + img.sourceName + "\n"
                + "Image URL: " + img.imageUrl + "\n"
                + "Tell Kate warmly in one or two short natural spoken sentences that you pulled this "
                + img.query + " picture from the web and displayed it right in her chat. Do not read the URL aloud.";
    }

    /** Build the enriched user prompt sent to /ai/voice-turn after running a live web search. */
    public static String buildVoiceSearchPrompt(String userText, List<LiveReasoningEngine.SearchSource> sources) {
        if (sources == null || sources.isEmpty()) return userText == null ? "" : userText.trim();
        StringBuilder sb = new StringBuilder(userText == null ? "" : userText.trim());
        sb.append("\n\n[SourceHub Live Web Search Results — ALREADY FETCHED LIVE]:\n");
        for (int i = 0; i < sources.size(); i++) {
            LiveReasoningEngine.SearchSource s = sources.get(i);
            sb.append(i + 1).append(". ").append(s.title);
            if (!s.snippet.isEmpty()) sb.append(": ").append(s.snippet);
            sb.append("\n");
        }
        sb.append("Answer Kate directly and naturally using these live web search results in plain spoken sentences with zero markdown or raw URLs.");
        return sb.toString();
    }

    private static String httpGet(String urlStr, int connectMs, int readMs) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "application/json");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return "";
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
