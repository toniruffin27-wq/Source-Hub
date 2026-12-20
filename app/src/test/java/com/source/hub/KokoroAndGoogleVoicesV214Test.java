package com.source.hub;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class KokoroAndGoogleVoicesV214Test {


    /** Minimal loopback HTTP/1.1 stub (one request per connection). */
    static final class Stub implements AutoCloseable {
        final ServerSocket server;
        final String path;
        final byte[] body;
        final AtomicReference<String> seen;
        volatile boolean run = true;
        Stub(String path, byte[] body, AtomicReference<String> seen) throws Exception {
            this.server = new ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"));
            this.path = path; this.body = body; this.seen = seen;
            Thread t = new Thread(this::loop);
            t.setDaemon(true);
            t.start();
        }
        String base() { return "http://127.0.0.1:" + server.getLocalPort(); }
        void loop() {
            while (run) {
                try (Socket s = server.accept()) {
                    java.io.InputStream in = s.getInputStream();
                    java.io.ByteArrayOutputStream head = new java.io.ByteArrayOutputStream();
                    int b; int state = 0;
                    while ((b = in.read()) != -1) {
                        head.write(b);
                        state = (b == '\r') ? (state == 2 ? 3 : 1) : (b == '\n' ? (state == 1 ? 2 : state == 3 ? 4 : 0) : 0);
                        if (state == 4) break;
                    }
                    String h = head.toString("UTF-8");
                    int len = 0;
                    for (String line : h.split("\r\n")) {
                        if (line.toLowerCase().startsWith("content-length:")) len = Integer.parseInt(line.substring(15).trim());
                    }
                    byte[] req = new byte[len];
                    int off = 0;
                    while (off < len) { int n = in.read(req, off, len - off); if (n < 0) break; off += n; }
                    if (seen != null) seen.set(new String(req, StandardCharsets.UTF_8));
                    boolean ok = h.startsWith("POST " + path + " ");
                    byte[] out = ok ? body : "{}".getBytes(StandardCharsets.UTF_8);
                    OutputStream os = s.getOutputStream();
                    os.write(("HTTP/1.1 " + (ok ? "200 OK" : "404 Not Found") + "\r\nContent-Length: " + out.length
                            + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                    os.write(out);
                    os.flush();
                } catch (Exception ignored) {}
            }
        }
        public void close() { run = false; try { server.close(); } catch (Exception ignored) {} }
    }

    private static byte[] fakeMp3(int n) {
        byte[] b = new byte[n];
        b[0] = (byte) 0xFF; b[1] = (byte) 0xFB;
        for (int i = 2; i < n; i++) b[i] = (byte) (i & 0x7F);
        return b;
    }

    private static byte[] fakeWav(int n) {
        byte[] b = new byte[n];
        b[0] = 'R'; b[1] = 'I'; b[2] = 'F'; b[3] = 'F';
        return b;
    }

    @Test
    public void enginesNormalizeAndLabelCleanly() {
        assertEquals(ExtraVoices.ENGINE_STUDIO, ExtraVoices.normalizeEngine(null));
        assertEquals(ExtraVoices.ENGINE_STUDIO, ExtraVoices.normalizeEngine("anything"));
        assertEquals(ExtraVoices.ENGINE_KOKORO_LOCAL, ExtraVoices.normalizeEngine("kokoro_local"));
        assertEquals(ExtraVoices.ENGINE_KOKORO_CLOUD, ExtraVoices.normalizeEngine(" KOKORO_CLOUD "));
        assertEquals(ExtraVoices.ENGINE_GOOGLE, ExtraVoices.normalizeEngine("google_cloud"));
        assertTrue(ExtraVoices.isStudio(""));
        assertFalse(ExtraVoices.isStudio("google_cloud"));
        assertEquals("Kokoro (Cloud)", ExtraVoices.engineLabel("kokoro_cloud"));
        assertEquals("Google Cloud", ExtraVoices.engineLabel("google_cloud"));
    }

    @Test
    public void kokoroLocalAndCloudVoiceChoicesAreRestored() {
        assertTrue(ExtraVoices.KOKORO_LOCAL_VOICES.length >= 6);
        boolean heart = false, michael = false;
        for (ExtraVoices.Choice c : ExtraVoices.KOKORO_LOCAL_VOICES) {
            if (c.id.equals("af_heart")) heart = true;
            if (c.id.equals("am_michael")) michael = true;
        }
        assertTrue(heart);
        assertTrue(michael);
        assertEquals("http://127.0.0.1:8880", ExtraVoices.KOKORO_FASTAPI_BASE);
        assertEquals("http://127.0.0.1:8096", ExtraVoices.SOURCE_VOICE_BASE);

        // Cloud Kokoro choices map to the bridge's Kokoro IDs exactly
        assertEquals(6, ExtraVoices.KOKORO_CLOUD_VOICES.length);
        String[][] expect = {{"coral", "af_heart"}, {"shimmer", "af_bella"}, {"verse", "af_sarah"},
                {"ash", "am_michael"}, {"sage", "am_adam"}, {"ballad", "bm_george"}};
        for (int i = 0; i < expect.length; i++) {
            assertEquals(expect[i][0], ExtraVoices.KOKORO_CLOUD_VOICES[i].id);
            assertEquals(expect[i][1], ExtraVoices.kokoroIdForCloudChoice(expect[i][0]));
        }
        // Studio Cloud Voices still map as before
        assertEquals(6, VoiceProsody.CORE_VOICES.size());
        assertEquals("coral", VoiceEngine.mapToStudioVoice("Eve"));
    }

    @Test
    public void googleCloudVoiceChoicesAndKeyResolution() throws Exception {
        boolean studio = false, neural2 = false, chirp = false;
        for (ExtraVoices.Choice c : ExtraVoices.GOOGLE_VOICES) {
            if (c.id.contains("-Studio-")) studio = true;
            if (c.id.contains("-Neural2-")) neural2 = true;
            if (c.id.contains("Chirp3-HD")) chirp = true;
        }
        assertTrue(studio && neural2 && chirp);
        assertEquals("en-US", ExtraVoices.googleLanguageCode("en-US-Neural2-F"));
        assertEquals("en-GB", ExtraVoices.googleLanguageCode("en-GB-Neural2-A"));

        assertEquals("tts-key", ExtraVoices.resolveGoogleKey(" tts-key ", "gem"));
        assertEquals("gem", ExtraVoices.resolveGoogleKey("", "gem"));
        assertEquals("", ExtraVoices.resolveGoogleKey(null, null));

        JSONObject body = new JSONObject(ExtraVoices.googleRequestBody("Hello Kate", "en-US-Studio-O", 1.0f));
        assertEquals("Hello Kate", body.getJSONObject("input").getString("text"));
        assertEquals("en-US-Studio-O", body.getJSONObject("voice").getString("name"));
        assertEquals("en-US", body.getJSONObject("voice").getString("languageCode"));
        assertEquals("MP3", body.getJSONObject("audioConfig").getString("audioEncoding"));

        byte[] mp3 = fakeMp3(600);
        byte[] parsed = ExtraVoices.parseGoogleAudio(new JSONObject()
                .put("audioContent", Base64.getEncoder().encodeToString(mp3)).toString());
        assertArrayEquals(mp3, parsed);
        try {
            ExtraVoices.parseGoogleAudio("{}");
            fail("empty audio must fail");
        } catch (Exception expected) {}
        try {
            ExtraVoices.googleSynth("", "hi", "en-US-Studio-O", 1f);
            fail("no key must fail so Studio fallback runs");
        } catch (Exception expected) {}
    }

    @Test
    public void cloudKokoroPayloadReadsWordForWordThroughBridge() throws Exception {
        JSONObject p = ExtraVoices.kokoroCloudPayload("Read me", "shimmer");
        assertEquals("hexgrad/kokoro-82m", p.getString("model"));
        assertEquals("shimmer", p.getString("voice"));
        assertTrue(p.getString("systemPrompt").toLowerCase().contains("word for word"));
        assertEquals("Read me", p.getString("prompt"));
        assertEquals("coral", ExtraVoices.kokoroCloudPayload("x", "").getString("voice"));
        assertTrue(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL.startsWith("https://sourcehub-bridge."));
    }

    @Test
    public void localKokoroUses8880ThenFallsBackToSourceVoice8096() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>("");
        Stub fast = new Stub("/v1/audio/speech", fakeMp3(800), seen);
        Stub sv = new Stub("/tts", fakeWav(900), null);
        String fastBase = fast.base();
        String svBase = sv.base();
        int closedPort;
        try (java.net.ServerSocket ss = new java.net.ServerSocket(0)) { closedPort = ss.getLocalPort(); }
        String closed = "http://127.0.0.1:" + closedPort;
        try {
            ExtraVoices.Audio a = ExtraVoices.localKokoroSynth("Hello", "af_bella", 1.0f, fastBase, svBase);
            assertEquals("mp3", a.ext);
            assertEquals("kokoro-fastapi:8880", a.source);
            JSONObject req = new JSONObject(seen.get());
            assertEquals("af_bella", req.getString("voice"));
            assertEquals("Hello", req.getString("input"));

            ExtraVoices.Audio b = ExtraVoices.localKokoroSynth("Hello", "am_adam", 1.0f, closed, svBase);
            assertEquals("wav", b.ext);
            assertEquals("source_voice:8096", b.source);

            try {
                ExtraVoices.localKokoroSynth("Hello", "af_heart", 1.0f, closed, closed);
                fail("neither local server running must throw so cloud Kokoro fallback runs");
            } catch (Exception expected) {}
        } finally {
            fast.close();
            sv.close();
        }
        JSONObject svBody = new JSONObject(ExtraVoices.sourceVoiceBody("Hi", "", 1f));
        assertEquals("af_heart", svBody.getString("voice"));
    }

    @Test
    public void voiceSettingsPageExposesAllThreeVoiceFamilies() throws Exception {
        File f = new File("src/main/java/com/source/hub/NativeActivity.java");
        if (!f.isFile()) f = new File("app/src/main/java/com/source/hub/NativeActivity.java");
        String src = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        assertTrue(src.contains("\"Studio Cloud Voices\""));
        assertTrue(src.contains("Kokoro Voices • Local (Termux)"));
        assertTrue(src.contains("Kokoro Voices • Cloud"));
        assertTrue(src.contains("\"Google Cloud Voices\""));
        assertTrue(src.contains("Save Google Cloud Key"));
        assertTrue(src.contains("routeAltVoiceOutput"));
    }

    @Test
    public void standingRulesHoldForV214() throws Exception {
        File dir = new File("src/main");
        if (!dir.isDirectory()) dir = new File("app/src/main");
        try (java.util.stream.Stream<java.nio.file.Path> walk = Files.walk(dir.toPath())) {
            for (java.nio.file.Path p : (Iterable<java.nio.file.Path>) walk.filter(Files::isRegularFile)::iterator) {
                String n = p.toString();
                if (!(n.endsWith(".java") || n.endsWith(".xml"))) continue;
                String t = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                assertFalse(n + " uses FLAG_SECURE", t.contains("FLAG_SECURE"));
                assertFalse(n + " uses Google SpeechRecognizer", t.contains("android.speech.SpeechRecognizer") || t.contains("SpeechRecognizer.create"));
                assertFalse(n + " has UNTESTED label", t.contains("UNTESTED"));
            }
        }
        File g = new File("build.gradle");
        if (!g.isFile()) g = new File("app/build.gradle");
        String gradle = new String(Files.readAllBytes(g.toPath()), StandardCharsets.UTF_8);
        assertTrue(gradle.contains("versionCode 26"));
        assertTrue(gradle.contains("versionName \"2.1.5\""));
    }
}
