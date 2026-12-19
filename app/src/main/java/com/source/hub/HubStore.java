package com.source.hub;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class HubStore {
    private HubStore() {}

    public static final class Net {
        public boolean ok;
        public int code;
        public String text = "";
        public byte[] raw = new byte[0];
        public String error = "";
        public int bytes;
        public long ms;
    }

    public static File hubDir(Context context) {
        File dir = new File(context.getFilesDir(), "hub");
        dir.mkdirs();
        return dir;
    }

    public static File safeFile(Context context, String name) {
        if (name == null || !name.matches("[A-Za-z0-9._-]{1,80}")) return null;
        return new File(hubDir(context), name);
    }

    public static String read(Context context, String name) {
        File file = safeFile(context, name);
        if (file == null || !file.isFile()) return "";
        try {
            FileInputStream in = new FileInputStream(file);
            byte[] data = new byte[(int) Math.min(file.length(), 200000)];
            int n = 0;
            while (n < data.length) {
                int got = in.read(data, n, data.length - n);
                if (got < 0) break;
                n += got;
            }
            in.close();
            if (n <= 0) return "";
            return new String(data, 0, n, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public static String write(Context context, String name, String text) {
        File file = safeFile(context, name);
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

    public static String remove(Context context, String name) {
        File file = safeFile(context, name);
        if (file == null || !file.isFile()) return "missing";
        return file.delete() ? "removed" : "not removed";
    }

    public static String list(Context context) {
        String[] names = hubDir(context).list();
        if (names == null || names.length == 0) return "";
        StringBuilder sb = new StringBuilder();
        for (String name : names) {
            if (sb.length() > 0) sb.append("\n");
            File file = new File(hubDir(context), name);
            sb.append(name).append("  ").append(file.length()).append(" bytes");
        }
        return sb.toString();
    }

    private static SecretKey vaultKey() throws Exception {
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

    public static String vaultPut(Context context, String key, String value) {
        if (key == null || !key.matches("[a-z0-9-]{1,40}") || value == null) return "not saved";
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, vaultKey());
            byte[] iv = cipher.getIV();
            byte[] secret = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] packed = new byte[iv.length + secret.length];
            System.arraycopy(iv, 0, packed, 0, iv.length);
            System.arraycopy(secret, 0, packed, iv.length, secret.length);
            return write(context, "vault-" + key + ".bin", Base64.encodeToString(packed, Base64.NO_WRAP));
        } catch (Exception e) {
            return "not saved";
        }
    }

    public static String vaultGet(Context context, String key) {
        if (key == null || !key.matches("[a-z0-9-]{1,40}")) return "";
        try {
            String packedText = read(context, "vault-" + key + ".bin");
            if (packedText.length() == 0) return "";
            byte[] packed = Base64.decode(packedText, Base64.NO_WRAP);
            if (packed.length < 13) return "";
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, vaultKey(), new GCMParameterSpec(128, packed, 0, 12));
            return new String(cipher.doFinal(packed, 12, packed.length - 12), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public static String clearApprovals(Context context) {
        String[] names = hubDir(context).list();
        if (names == null) return "0 cleared";
        int n = 0;
        for (String name : names) {
            if (name.startsWith("vault-allow-") && name.endsWith(".bin") && new File(hubDir(context), name).delete()) n++;
        }
        return n + " cleared";
    }

    public static boolean allowed(Context context, String action) {
        return "yes".equals(vaultGet(context, "allow-" + action));
    }

    public static String allow(Context context, String action) {
        return vaultPut(context, "allow-" + action, "yes");
    }

    public static boolean blockedHost(String host) {
        if (host == null || host.length() == 0) return true;
        String h = host.toLowerCase();
        if (h.equals("localhost") || h.equals("0.0.0.0") || h.equals("::1") || h.equals("[::1]")) return true;
        if (h.endsWith(".local") || h.endsWith(".internal") || h.equals("metadata.google.internal")) return true;
        if (h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.") || h.startsWith("169.254.")) return true;
        if (h.startsWith("172.")) {
            int dot = h.indexOf('.', 4);
            if (dot > 4) {
                try {
                    int second = Integer.parseInt(h.substring(4, dot));
                    if (second >= 16 && second <= 31) return true;
                } catch (NumberFormatException ignored) {
                    return true;
                }
            }
        }
        return false;
    }

    public static Net localModel(String body) {
        Net net = new Net();
        long start = System.currentTimeMillis();
        if (body == null || body.length() == 0 || body.length() > 100000) {
            net.error = "bad body";
            net.ms = System.currentTimeMillis() - start;
            return net;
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
            net.code = conn.getResponseCode();
            net.text = readLimited(net.code >= 400 ? conn.getErrorStream() : conn.getInputStream(), 100000);
            net.bytes = net.text.getBytes(StandardCharsets.UTF_8).length;
            net.ok = net.code >= 200 && net.code < 300;
            if (!net.ok && net.error.length() == 0) net.error = "HTTP " + net.code;
        } catch (Exception e) {
            net.error = e.getMessage() == null ? "model" : e.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
            net.ms = System.currentTimeMillis() - start;
        }
        return net;
    }

    public static Net localTags() {
        Net net = new Net();
        long start = System.currentTimeMillis();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL("http://127.0.0.1:11434/api/tags").openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(8000);
            conn.setRequestMethod("GET");
            net.code = conn.getResponseCode();
            net.text = readLimited(net.code >= 400 ? conn.getErrorStream() : conn.getInputStream(), 100000);
            net.bytes = net.text.getBytes(StandardCharsets.UTF_8).length;
            net.ok = net.code >= 200 && net.code < 300;
            if (!net.ok) net.error = "HTTP " + net.code;
        } catch (Exception e) {
            net.error = e.getMessage() == null ? "model" : e.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
            net.ms = System.currentTimeMillis() - start;
        }
        return net;
    }

    public static Net github(String method, String path, String token, String body) {
        Net net = new Net();
        if (path == null || !path.startsWith("/") || path.contains("..") || path.contains("://")) {
            net.error = "bad path";
            return net;
        }
        boolean mine = path.equals("/user")
                || path.startsWith("/user/repos")
                || path.startsWith("/repos/toniruffin27-wq/");
        if (!mine) {
            net.error = "bad path";
            return net;
        }
        return https(method, "https://api.github.com" + path, token == null || token.length() == 0 ? "" : "Bearer " + token, body, 200000);
    }

    public static Net https(String method, String url, String auth, String body, int maxBytes) {
        Net net = new Net();
        long start = System.currentTimeMillis();
        if (url == null || !url.startsWith("https://") || url.contains(" ") || url.contains("\n")) {
            net.error = "bad url";
            net.ms = System.currentTimeMillis() - start;
            return net;
        }
        String verb = method == null || method.length() == 0 ? "GET" : method.toUpperCase();
        if (!verb.equals("GET") && !verb.equals("POST") && !verb.equals("PUT") && !verb.equals("PATCH") && !verb.equals("DELETE")) {
            net.error = "bad method";
            net.ms = System.currentTimeMillis() - start;
            return net;
        }
        String current = url;
        HttpURLConnection conn = null;
        try {
            for (int hop = 0; hop < 5; hop++) {
                URL target = new URL(current);
                String host = target.getHost() == null ? "" : target.getHost().toLowerCase();
                if (!"https".equalsIgnoreCase(target.getProtocol()) || blockedHost(host)) {
                    net.error = "blocked";
                    return net;
                }
                conn = (HttpURLConnection) target.openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod(verb);
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setRequestProperty("Accept", "application/json, text/plain, */*");
                conn.setRequestProperty("User-Agent", "SourceHub");
                if (auth != null && auth.length() > 0) {
                    conn.setRequestProperty("Authorization", auth.length() > 400 ? auth.substring(0, 400) : auth);
                }
                if (body != null && body.length() > 0 && !verb.equals("GET") && hop == 0) {
                    byte[] data = body.getBytes(StandardCharsets.UTF_8);
                    if (data.length > 100000) {
                        net.error = "too large";
                        return net;
                    }
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json");
                    OutputStream out = conn.getOutputStream();
                    out.write(data);
                    out.close();
                }
                int code = conn.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    conn = null;
                    if (loc == null) {
                        net.code = code;
                        net.error = "redirect";
                        return net;
                    }
                    URL next = new URL(target, loc);
                    current = next.toString();
                    verb = "GET";
                    continue;
                }
                net.code = code;
                net.raw = readBytes(code >= 400 ? conn.getErrorStream() : conn.getInputStream(), maxBytes);
                net.bytes = net.raw.length;
                boolean zip = net.raw.length >= 2 && net.raw[0] == 'P' && net.raw[1] == 'K';
                if (zip) net.text = "";
                else if (net.raw.length > 500000) net.text = new String(net.raw, 0, 500000, StandardCharsets.UTF_8);
                else net.text = new String(net.raw, StandardCharsets.UTF_8);
                net.ok = code >= 200 && code < 300;
                if (!net.ok) net.error = "HTTP " + code;
                return net;
            }
            net.error = "too many redirects";
        } catch (Exception e) {
            net.error = e.getMessage() == null ? "request failed" : e.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
            net.ms = System.currentTimeMillis() - start;
        }
        return net;
    }

    public static File saveCache(Context context, String name, byte[] data) throws Exception {
        if (name == null || !name.matches("[A-Za-z0-9._-]{1,80}")) throw new IllegalArgumentException("bad name");
        if (data == null) throw new IllegalArgumentException("empty");
        File file = new File(context.getCacheDir(), name);
        FileOutputStream out = new FileOutputStream(file, false);
        out.write(data);
        out.close();
        return file;
    }

    private static String readLimited(InputStream stream, int max) throws Exception {
        if (stream == null) return "";
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null && sb.length() < max) sb.append(line);
        reader.close();
        return sb.toString();
    }

    private static byte[] readBytes(InputStream stream, int max) throws Exception {
        if (stream == null) return new byte[0];
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = stream.read(buf)) >= 0 && out.size() < max) {
            int room = max - out.size();
            out.write(buf, 0, Math.min(n, room));
        }
        stream.close();
        return out.toByteArray();
    }
}
