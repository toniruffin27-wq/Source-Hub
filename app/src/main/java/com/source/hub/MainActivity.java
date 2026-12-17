package com.source.hub;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.location.Location;
import android.location.LocationManager;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Date;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int CHECK_TTS = 41;
    private WebView web;
    private TextToSpeech tts;
    private SpeechRecognizer recognizer;
    private boolean ttsReady;
    private boolean keepListening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 21);
        }
        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setDatabaseEnabled(true);
        web.addJavascriptInterface(new Hub(), "Hub");
        web.loadUrl("file:///android_asset/www/index.html");
        setContentView(web);
        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) {
                tts.setLanguage(Locale.US);
            }
            Intent check = new Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA);
            try {
                startActivityForResult(check, CHECK_TTS);
            } catch (Exception ignored) {
                installVoiceData();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CHECK_TTS && resultCode != TextToSpeech.Engine.CHECK_VOICE_DATA_PASS) {
            installVoiceData();
        }
    }

    private void installVoiceData() {
        try {
            startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));
        } catch (Exception ignored) {
        }
    }

    private void stopSpeaking() {
        if (tts != null) tts.stop();
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) recognizer.destroy();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    private File hubDir() {
        File dir = new File(getFilesDir(), "hub");
        dir.mkdirs();
        return dir;
    }

    private File safeFile(String name) {
        if (name == null || !name.matches("[A-Za-z0-9._-]{1,80}")) return null;
        return new File(hubDir(), name);
    }

    private SecretKey vaultKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias("sourcehub")) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder("sourcehub", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build());
            generator.generateKey();
        }
        return (SecretKey) store.getKey("sourcehub", null);
    }


    private boolean blockedHost(String host) {
        if (host == null || host.length() == 0) return true;
        if (host.equals("localhost") || host.equals("0.0.0.0") || host.equals("::1") || host.equals("[::1]")) return true;
        if (host.endsWith(".local") || host.endsWith(".internal") || host.equals("metadata.google.internal")) return true;
        if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) return true;
        if (host.startsWith("172.")) {
            int dot = host.indexOf('.', 4);
            if (dot > 4) {
                try {
                    int second = Integer.parseInt(host.substring(4, dot));
                    if (second >= 16 && second <= 31) return true;
                } catch (NumberFormatException ignored) {
                    return true;
                }
            }
        }
        return false;
    }

    private String readLimited(InputStream stream) throws Exception {
        if (stream == null) return "";
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null && sb.length() < 100000) sb.append(line);
        reader.close();
        return sb.toString();
    }

    public class Hub {
        @JavascriptInterface
        public void open(String url) {
            if (url == null) return;
            boolean drive = url.startsWith("https://drive.google.com/uc?export=download&id=")
                    && url.length() < 180
                    && url.substring("https://drive.google.com/uc?export=download&id=".length()).matches("[A-Za-z0-9_-]+");
            boolean allowed = drive
                    || url.startsWith("https://github.com/toniruffin27-wq/")
                    || url.startsWith("https://raw.githubusercontent.com/toniruffin27-wq/")
                    || url.startsWith("https://cdn.jsdelivr.net/gh/toniruffin27-wq/");
            if (!allowed) return;
            final String target = url;
            runOnUiThread(() -> startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(target))));
        }

        @JavascriptInterface
        public void installVoices() {
            runOnUiThread(() -> installVoiceData());
        }

        @JavascriptInterface
        public String voiceList() {
            if (!ttsReady || tts == null) return "[]";
            Set<Voice> voices = tts.getVoices();
            if (voices == null || voices.isEmpty()) return "[]";
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Voice voice : voices) {
                if (voice.getName() == null) continue;
                if (!first) sb.append(",");
                first = false;
                sb.append("\"").append(voice.getName().replace("\\", "\\\\").replace("\"", "'")).append("\"");
            }
            sb.append("]");
            return sb.toString();
        }

        @JavascriptInterface
        public void speak(String text, String voiceName, float rate, float pitch) {
            if (!ttsReady || tts == null || text == null || text.length() == 0) return;
            runOnUiThread(() -> {
                tts.setSpeechRate(rate <= 0 ? 1f : rate);
                tts.setPitch(pitch <= 0 ? 1f : pitch);
                if (voiceName != null && tts.getVoices() != null) {
                    for (Voice voice : tts.getVoices()) {
                        if (voiceName.equals(voice.getName())) {
                            tts.setVoice(voice);
                            break;
                        }
                    }
                }
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hub");
            });
        }

        @JavascriptInterface
        public void stopSpeak() {
            runOnUiThread(() -> stopSpeaking());
        }

        @JavascriptInterface
        public void listen() {
            runOnUiThread(() -> {
                if (!SpeechRecognizer.isRecognitionAvailable(MainActivity.this)) return;
                if (recognizer != null) recognizer.destroy();
                recognizer = SpeechRecognizer.createSpeechRecognizer(MainActivity.this);
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US");
                recognizer.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle params) {}
                    @Override public void onBeginningOfSpeech() { stopSpeaking(); }
                    @Override public void onRmsChanged(float rmsdB) {}
                    @Override public void onBufferReceived(byte[] buffer) {}
                    @Override public void onEndOfSpeech() {}
                    @Override public void onError(int error) {
                        if (keepListening) recognizer.startListening(intent);
                    }
                    @Override public void onPartialResults(Bundle partial) { stopSpeaking(); }
                    @Override public void onEvent(int eventType, Bundle params) {}
                    @Override
                    public void onResults(Bundle results) {
                        ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        if (list != null && !list.isEmpty() && web != null) {
                            String heard = list.get(0).replace("\\", "\\\\").replace("'", "\\'");
                            web.evaluateJavascript("onHeard('" + heard + "')", null);
                        }
                        if (keepListening) recognizer.startListening(intent);
                    }
                });
                recognizer.startListening(intent);
            });
        }

        @JavascriptInterface
        public void listenLoop() {
            keepListening = true;
            listen();
        }

        @JavascriptInterface
        public void listenStop() {
            keepListening = false;
            runOnUiThread(() -> {
                if (recognizer != null) recognizer.stopListening();
            });
        }

        @JavascriptInterface
        public void browse(String url) {
            if (url == null || !url.startsWith("https://") || url.contains(" ")) return;
            writeFile("last-url.txt", url);
            Intent intent = new Intent(MainActivity.this, BrowserActivity.class);
            intent.putExtra("url", url);
            runOnUiThread(() -> startActivity(intent));
        }

        @JavascriptInterface
        public void dial(String number) {
            if (number == null) return;
            String digits = number.replaceAll("[^0-9+]", "");
            if (digits.length() < 3 || digits.length() > 16) return;
            runOnUiThread(() -> startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digits))));
        }

        @JavascriptInterface
        public void book(String title) {
            Intent intent = new Intent(Intent.ACTION_INSERT);
            intent.setData(CalendarContract.Events.CONTENT_URI);
            intent.putExtra(CalendarContract.Events.TITLE, title == null ? "Source Hub" : title);
            runOnUiThread(() -> {
                try {
                    startActivity(intent);
                } catch (Exception ignored) {
                }
            });
        }

        @JavascriptInterface
        public String files() {
            String[] names = hubDir().list();
            if (names == null || names.length == 0) return "";
            StringBuilder sb = new StringBuilder();
            for (String name : names) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(name);
            }
            return sb.toString();
        }

        @JavascriptInterface
        public String readFile(String name) {
            File file = safeFile(name);
            if (file == null || !file.isFile()) return "";
            try {
                FileInputStream in = new FileInputStream(file);
                byte[] data = new byte[(int) Math.min(file.length(), 200000)];
                int n = in.read(data);
                in.close();
                if (n <= 0) return "";
                return new String(data, 0, n, StandardCharsets.UTF_8);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public String writeFile(String name, String text) {
            File file = safeFile(name);
            if (file == null) return "bad name";
            try {
                byte[] data = (text == null ? "" : text).getBytes(StandardCharsets.UTF_8);
                if (data.length > 200000) return "too large";
                FileOutputStream out = new FileOutputStream(file, false);
                out.write(data);
                out.close();
                return "saved";
            } catch (Exception e) {
                return "not saved";
            }
        }

        @JavascriptInterface
        public String term(String line) {
            if (line == null) return "";
            String trimmed = line.trim();
            int space = trimmed.indexOf(' ');
            String cmd = space < 0 ? trimmed : trimmed.substring(0, space);
            String rest = space < 0 ? "" : trimmed.substring(space + 1);
            if (cmd.equals("help")) return "help, ls, date, pwd, echo, cat, write, rm";
            if (cmd.equals("write")) {
                int cut = rest.indexOf(' ');
                if (cut < 1) return "write name text";
                return writeFile(rest.substring(0, cut).trim(), rest.substring(cut + 1));
            }
            if (cmd.equals("rm")) {
                File file = safeFile(rest.trim());
                if (file == null || !file.isFile()) return "missing";
                return file.delete() ? "removed" : "not removed";
            }
            if (cmd.equals("ls")) return files();
            if (cmd.equals("date")) return new Date().toString();
            if (cmd.equals("pwd")) return hubDir().getAbsolutePath();
            if (cmd.equals("echo")) return rest;
            if (cmd.equals("cat")) return readFile(rest.trim());
            return "unknown command";
        }

        @JavascriptInterface
        public String vaultPut(String key, String value) {
            if (key == null || !key.matches("[a-z0-9-]{1,40}") || value == null) return "not saved";
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, vaultKey());
                byte[] iv = cipher.getIV();
                byte[] secret = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
                byte[] packed = new byte[iv.length + secret.length];
                System.arraycopy(iv, 0, packed, 0, iv.length);
                System.arraycopy(secret, 0, packed, iv.length, secret.length);
                writeFile("vault-" + key + ".bin", android.util.Base64.encodeToString(packed, android.util.Base64.NO_WRAP));
                return "saved";
            } catch (Exception e) {
                return "not saved";
            }
        }

        @JavascriptInterface
        public String vaultGet(String key) {
            if (key == null || !key.matches("[a-z0-9-]{1,40}")) return "";
            try {
                String packedText = readFile("vault-" + key + ".bin");
                if (packedText.length() == 0) return "";
                byte[] packed = android.util.Base64.decode(packedText, android.util.Base64.NO_WRAP);
                if (packed.length < 13) return "";
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, vaultKey(), new GCMParameterSpec(128, packed, 0, 12));
                return new String(cipher.doFinal(packed, 12, packed.length - 12), StandardCharsets.UTF_8);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public String github(String method, String path, String token, String body) {
            if (path == null || !path.startsWith("/") || path.contains("..") || path.contains("://")) {
                return "{\"ok\":false,\"error\":\"bad path\"}";
            }
            boolean mine = path.equals("/user")
                    || path.startsWith("/user/repos")
                    || path.startsWith("/repos/toniruffin27-wq/");
            if (!mine) return "{\"ok\":false,\"error\":\"bad path\"}";
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL("https://api.github.com" + path).openConnection();
                conn.setRequestMethod(method == null || method.length() == 0 ? "GET" : method);
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "SourceHub");
                if (token != null && token.length() > 0) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }
                if (body != null && body.length() > 0) {
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json");
                    OutputStream out = conn.getOutputStream();
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                    out.close();
                }
                int code = conn.getResponseCode();
                InputStream stream = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = "";
                if (stream != null) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close();
                    text = sb.toString();
                }
                String escaped = text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
                boolean ok = code >= 200 && code < 300;
                return "{\"ok\":" + ok + ",\"code\":" + code + ",\"body\":\"" + escaped + "\"}";
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "request failed" : e.getMessage().replace("\"", "'");
                return "{\"ok\":false,\"error\":\"" + msg + "\"}";
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        @JavascriptInterface
        public String http(String method, String url, String token, String body) {
            if (url == null || !url.startsWith("https://") || url.contains(" ") || url.contains("\n")) {
                return "{\"ok\":false,\"error\":\"bad url\"}";
            }
            HttpURLConnection conn = null;
            try {
                URL target = new URL(url);
                String host = target.getHost() == null ? "" : target.getHost().toLowerCase();
                if (blockedHost(host)) return "{\"ok\":false,\"error\":\"blocked\"}";
                String verb = method == null || method.length() == 0 ? "GET" : method.toUpperCase();
                if (!verb.equals("GET") && !verb.equals("POST") && !verb.equals("PUT") && !verb.equals("PATCH") && !verb.equals("DELETE")) {
                    return "{\"ok\":false,\"error\":\"bad method\"}";
                }
                conn = (HttpURLConnection) target.openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod(verb);
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Accept", "application/json, text/plain");
                conn.setRequestProperty("User-Agent", "SourceHub");
                if (token != null && token.length() > 0) {
                    conn.setRequestProperty("Authorization", token.length() > 400 ? token.substring(0, 400) : token);
                }
                if (body != null && body.length() > 0 && !verb.equals("GET")) {
                    byte[] data = body.getBytes(StandardCharsets.UTF_8);
                    if (data.length > 100000) return "{\"ok\":false,\"error\":\"too large\"}";
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json");
                    OutputStream out = conn.getOutputStream();
                    out.write(data);
                    out.close();
                }
                int code = conn.getResponseCode();
                if (code >= 300 && code < 400) {
                    return "{\"ok\":false,\"code\":" + code + ",\"error\":\"redirect\"}";
                }
                String text = readLimited(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
                String escaped = text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
                boolean ok = code >= 200 && code < 300;
                return "{\"ok\":" + ok + ",\"code\":" + code + ",\"body\":\"" + escaped + "\"}";
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "request failed" : e.getMessage().replace("\"", "'");
                return "{\"ok\":false,\"error\":\"" + msg + "\"}";
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        @JavascriptInterface
        public String localModel(String body) {
            if (body == null || body.length() == 0 || body.length() > 100000) {
                return "{\"ok\":false,\"error\":\"bad body\"}";
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL("http://127.0.0.1:11434/api/chat").openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(60000);
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");
                OutputStream out = conn.getOutputStream();
                out.write(body.getBytes(StandardCharsets.UTF_8));
                out.close();
                int code = conn.getResponseCode();
                String text = readLimited(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
                String escaped = text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
                boolean ok = code >= 200 && code < 300;
                return "{\"ok\":" + ok + ",\"code\":" + code + ",\"body\":\"" + escaped + "\"}";
            } catch (Exception e) {
                return "{\"ok\":false,\"error\":\"model\"}";
            } finally {
                if (conn != null) conn.disconnect();
            }
        }

        @JavascriptInterface
        public void mail(String to, String subject, String body) {
            if (to == null || !to.matches("[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]{1,120}")) return;
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("mailto:" + to));
            intent.putExtra(Intent.EXTRA_SUBJECT, subject == null ? "" : subject);
            intent.putExtra(Intent.EXTRA_TEXT, body == null ? "" : body);
            runOnUiThread(() -> {
                try { startActivity(intent); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void alarm(int hour, int minute, String label) {
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return;
            Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM);
            intent.putExtra(AlarmClock.EXTRA_HOUR, hour);
            intent.putExtra(AlarmClock.EXTRA_MINUTES, minute);
            intent.putExtra(AlarmClock.EXTRA_MESSAGE, label == null || label.length() == 0 ? "Source Hub" : label);
            runOnUiThread(() -> {
                try { startActivity(intent); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void contact(String name, String phone) {
            if (name == null || name.length() < 1 || name.length() > 80) return;
            Intent intent = new Intent(ContactsContract.Intents.Insert.ACTION);
            intent.setType(ContactsContract.RawContacts.CONTENT_TYPE);
            intent.putExtra(ContactsContract.Intents.Insert.NAME, name);
            if (phone != null) intent.putExtra(ContactsContract.Intents.Insert.PHONE, phone);
            runOnUiThread(() -> {
                try { startActivity(intent); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void share(String text) {
            if (text == null || text.length() == 0) return;
            String payload = text.length() > 5000 ? text.substring(0, 5000) : text;
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, payload);
            runOnUiThread(() -> {
                try { startActivity(Intent.createChooser(intent, "Source Hub")); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public String where() {
            if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 22));
                return "permission";
            }
            try {
                LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
                if (manager == null) return "unknown";
                Location loc = manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                if (loc == null) return "unknown";
                return loc.getLatitude() + "," + loc.getLongitude();
            } catch (SecurityException e) {
                return "permission";
            }
        }

        @JavascriptInterface
        public String tailscale() {
            Intent launch = getPackageManager().getLaunchIntentForPackage("com.tailscale.ipn");
            if (launch == null) return "not installed";
            runOnUiThread(() -> {
                try { startActivity(launch); } catch (Exception ignored) { }
            });
            return "opened";
        }

    }
}
