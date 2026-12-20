package com.source.hub;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class WebSearchAndImageV215Test {

    @Test
    public void extractsImageQueriesFromNaturalLiveCallPhrasing() {
        assertEquals("the sunset",
                WebSearchAndImageClient.extractImageQuery("Can you search the web and get me a picture of the sunset"));
        assertEquals("sunset",
                WebSearchAndImageClient.normalizeSearchTerm(LiveReasoningEngine.extractImageQuery("Can you search the web and get me a picture of the sunset")));
        assertEquals("Mount Fuji",
                WebSearchAndImageClient.extractImageQuery("show me a photo of Mount Fuji please"));
        assertEquals("a golden retriever",
                WebSearchAndImageClient.extractImageQuery("find an image of a golden retriever"));
        assertEquals("a Bengal tiger",
                WebSearchAndImageClient.extractImageQuery("pull up a pic of a Bengal tiger"));
        assertEquals("a galaxy",
                WebSearchAndImageClient.extractImageQuery("a picture of a galaxy"));
        assertEquals("",
                WebSearchAndImageClient.extractImageQuery("What can you help me with in this app?"));
        assertFalse(WebSearchAndImageClient.prefersAiGeneratedImage(
                "Can you search the web and get me a picture of the sunset"));
        assertTrue(WebSearchAndImageClient.prefersAiGeneratedImage(
                "draw a picture of a cybernetic dragon"));
    }

    @Test
    public void extractsGeneralWebSearchQueriesWithoutFalsePositives() {
        assertEquals("the latest NASA mission",
                WebSearchAndImageClient.extractWebSearchQuery("search the web for the latest NASA mission"));
        assertEquals("Maryland weather",
                WebSearchAndImageClient.extractWebSearchQuery("look up Maryland weather please"));
        assertEquals("what's the latest news on space exploration",
                WebSearchAndImageClient.extractWebSearchQuery("what's the latest news on space exploration?"));
        // Image requests must NOT be misclassified as plain web search
        assertEquals("",
                WebSearchAndImageClient.extractWebSearchQuery("Can you search the web and get me a picture of the sunset"));
        // Casual greetings must NOT trigger web search
        assertEquals("",
                WebSearchAndImageClient.extractWebSearchQuery("Hello! How are you doing today?"));
    }

    @Test
    public void parsesOpenverseWikimediaAndWikipediaImageResponses() {
        String openverseJson = "{\"results\":["
                + "{\"title\":\"Flickr Mosaic: Sunsets\",\"url\":\"https://example.com/m.jpg\",\"thumbnail\":\"https://api.openverse.org/v1/images/m/thumb/\"},"
                + "{\"title\":\"Orange sunset\",\"url\":\"https://live.staticflickr.com/3080/sunset.jpg\",\"thumbnail\":\"https://api.openverse.org/v1/images/ok/thumb/\",\"foreign_landing_url\":\"https://flickr.com/p/1\"}"
                + "]}";
        WebSearchAndImageClient.ImageResult ov = WebSearchAndImageClient.parseOpenverseImageJson("sunset", openverseJson);
        assertTrue(ov.ok);
        assertEquals("Orange sunset", ov.title);
        assertEquals("https://api.openverse.org/v1/images/ok/thumb/", ov.imageUrl);
        assertEquals("Openverse", ov.sourceName);

        String wmJson = "{\"query\":{\"pages\":{\"123\":{\"title\":\"File:Mojave_sunset.jpg\",\"imageinfo\":[{\"mime\":\"image/jpeg\",\"thumburl\":\"https://upload.wikimedia.org/sunset_1024.jpg\",\"descriptionurl\":\"https://commons.wikimedia.org/wiki/File:Mojave_sunset.jpg\"}]}}}}";
        WebSearchAndImageClient.ImageResult wm = WebSearchAndImageClient.parseWikimediaCommonsImageJson("sunset", wmJson);
        assertTrue(wm.ok);
        assertEquals("Mojave_sunset.jpg", wm.title);
        assertEquals("https://upload.wikimedia.org/sunset_1024.jpg", wm.imageUrl);
        assertEquals("Wikimedia Commons", wm.sourceName);

        String wpJson = "{\"query\":{\"pages\":{\"99\":{\"title\":\"Sunset\",\"thumbnail\":{\"source\":\"https://thumb.wikimedia.org/sunset.jpg\"}}}}}";
        WebSearchAndImageClient.ImageResult wp = WebSearchAndImageClient.parseWikipediaPageImageJson("sunset", wpJson, "Wikipedia");
        assertTrue(wp.ok);
        assertEquals("Sunset", wp.title);
        assertEquals("https://thumb.wikimedia.org/sunset.jpg", wp.imageUrl);
    }

    @Test
    public void parsesDuckDuckGoInstantAnswerAndFormatsVoicePrompts() {
        String ddgJson = "{\"Heading\":\"Annapolis\",\"AbstractText\":\"Annapolis is the capital of Maryland.\",\"AbstractURL\":\"https://en.wikipedia.org/wiki/Annapolis\",\"RelatedTopics\":[{\"Text\":\"Maryland — U.S. state\",\"FirstURL\":\"https://duckduckgo.com/Maryland\"}]}";
        List<LiveReasoningEngine.SearchSource> sources = WebSearchAndImageClient.parseDuckDuckGoJson(ddgJson, 3);
        assertEquals(2, sources.size());
        assertEquals("Annapolis", sources.get(0).title);
        assertTrue(sources.get(0).snippet.contains("capital of Maryland"));

        String searchPrompt = WebSearchAndImageClient.buildVoiceSearchPrompt("look up Maryland capital", sources);
        assertTrue(searchPrompt.contains("[SourceHub Live Web Search Results"));
        assertTrue(searchPrompt.contains("Annapolis is the capital of Maryland."));

        WebSearchAndImageClient.ImageResult img = new WebSearchAndImageClient.ImageResult(
                true, "sunset", "Orange sunset", "https://example.com/sunset.jpg",
                "https://example.com/page", "Openverse", "image/jpeg", "");
        String imgPrompt = WebSearchAndImageClient.buildVoiceImagePrompt("get me a picture of the sunset", img);
        assertTrue(imgPrompt.contains("ALREADY FETCHED AND DISPLAYED INLINE"));
        assertTrue(imgPrompt.contains("Orange sunset"));
    }

    @Test
    public void liveVoiceSystemPromptListsRealCapabilitiesAndForbidsRefusals() {
        String sys = WebSearchAndImageClient.buildLiveVoiceSystemPrompt("Eve", "en-US");
        assertTrue(sys.contains("Eve"));
        assertTrue(sys.contains("live web search"));
        assertTrue(sys.contains("live web image fetching"));
        assertTrue(sys.contains("Termux"));
        assertTrue(sys.contains("Ollama"));
        assertTrue(sys.contains("Vault"));
        assertTrue(sys.contains("NEVER claim you cannot browse the web"));
    }

    @Test
    public void nativeActivityAndBuildConfigWireV215CleanlyWithZeroRegressions() throws Exception {
        File srcRoot = new File("src/main");
        if (!srcRoot.isDirectory()) srcRoot = new File("app/src/main");
        assertTrue(srcRoot.isDirectory());

        File naFile = new File(srcRoot, "java/com/source/hub/NativeActivity.java");
        String na = new String(Files.readAllBytes(naFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(na.contains("WebSearchAndImageClient.extractImageQuery"));
        assertTrue(na.contains("WebSearchAndImageClient.extractWebSearchQuery"));
        assertTrue(na.contains("WebSearchAndImageClient.fetchWebImage"));
        assertTrue(na.contains("WebSearchAndImageClient.buildLiveVoiceSystemPrompt"));
        assertTrue(na.contains("setClipToOutline(true)"));
        assertTrue(na.contains("SourceHub v2.2.0 (vc27)"));

        try (Stream<Path> walk = Files.walk(srcRoot.toPath())) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                if (!Files.isRegularFile(p)) continue;
                String n = p.toString();
                if (!(n.endsWith(".java") || n.endsWith(".xml"))) continue;
                String t = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                assertFalse(n + " uses FLAG_SECURE", t.contains("FLAG_SECURE"));
                assertFalse(n + " uses Google SpeechRecognizer",
                        t.contains("android.speech.SpeechRecognizer") || t.contains("SpeechRecognizer.create"));
                assertFalse(n + " has UNTESTED label", t.contains("UNTESTED"));
            }
        }

        File g = new File("build.gradle");
        if (!g.isFile()) g = new File("app/build.gradle");
        String gradle = new String(Files.readAllBytes(g.toPath()), StandardCharsets.UTF_8);
        assertTrue(gradle.contains("versionCode 27"));
        assertTrue(gradle.contains("versionName \"2.2.0\""));
    }
}
