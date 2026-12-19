package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM Encrypted Vault for Logins (with site + usage hints), Payment Cards (with OCR card parser),
 * Contacts, and API Secrets. Never prints raw secrets into logs or chat — autofills by reference only.
 */
public final class VaultStore {
    private final File vaultFile;
    private final SecretKey key;

    public static final class VaultEntry {
        public final String id;
        public final String kind; // login, card, contact, secret
        public final String label;
        public final String hint;
        public final String secretValue;

        public VaultEntry(String id, String kind, String label, String hint, String secretValue) {
            this.id = id;
            this.kind = kind;
            this.label = label;
            this.hint = hint == null ? "" : hint;
            this.secretValue = secretValue == null ? "" : secretValue;
        }

        public String redactedDisplay() {
            return "[" + kind.toUpperCase() + "] " + label + (hint.isEmpty() ? "" : " (" + hint + ")") + " • [ENCRYPTED]";
        }
    }

    public VaultStore(File baseDir, SecretKey customKey) {
        baseDir.mkdirs();
        this.vaultFile = new File(baseDir, "vault.gcm");
        this.key = customKey != null ? customKey : loadOrCreateLocalKey(new File(baseDir, ".vault.key"));
    }

    private static SecretKey loadOrCreateLocalKey(File keyFile) {
        try {
            if (keyFile.isFile() && keyFile.length() == 32) {
                byte[] raw = new byte[32];
                try (FileInputStream in = new FileInputStream(keyFile)) {
                    if (in.read(raw) == 32) return new SecretKeySpec(raw, "AES");
                }
            }
            KeyGenerator kg = KeyGenerator.getInstance("AES");
            kg.init(256);
            SecretKey sk = kg.generateKey();
            try (FileOutputStream out = new FileOutputStream(keyFile, false)) {
                out.write(sk.getEncoded());
            }
            return sk;
        } catch (Exception e) {
            return new SecretKeySpec(new byte[32], "AES");
        }
    }

    public synchronized VaultEntry put(String kind, String label, String hint, String secretValue) {
        List<VaultEntry> all = list();
        all.removeIf(e -> e.kind.equals(kind) && e.label.equalsIgnoreCase(label));
        VaultEntry entry = new VaultEntry("v-" + System.currentTimeMillis(), kind, label, hint, secretValue);
        all.add(0, entry);
        save(all);
        return entry;
    }

    public synchronized VaultEntry find(String kind, String label) {
        for (VaultEntry e : list()) {
            if (e.kind.equalsIgnoreCase(kind) && e.label.equalsIgnoreCase(label)) return e;
        }
        return null;
    }

    public synchronized boolean delete(String id) {
        List<VaultEntry> all = list();
        boolean rem = all.removeIf(e -> e.id.equals(id));
        if (rem) save(all);
        return rem;
    }

    public synchronized List<VaultEntry> list() {
        List<VaultEntry> out = new ArrayList<>();
        if (!vaultFile.isFile()) return out;
        try {
            String plain = decryptFile();
            if (plain.isEmpty()) return out;
            JSONArray arr = new JSONArray(plain);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new VaultEntry(o.optString("id"), o.optString("kind"), o.optString("label"),
                        o.optString("hint"), o.optString("secret")));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static JSONObject parseCardFromOcrText(String ocrText) {
        JSONObject out = new JSONObject();
        if (ocrText == null) return out;
        try {
            Matcher num = Pattern.compile("(?:\\d[ -]*?){13,16}").matcher(ocrText);
            if (num.find()) out.put("number", num.group().replaceAll("[^0-9]", ""));
            Matcher exp = Pattern.compile("(0[1-9]|1[0-2])\\s*/\\s*(\\d{2,4})").matcher(ocrText);
            if (exp.find()) out.put("expiry", exp.group(1) + "/" + exp.group(2));
        } catch (Exception ignored) {}
        return out;
    }

    private void save(List<VaultEntry> all) {
        try {
            JSONArray arr = new JSONArray();
            for (VaultEntry e : all) {
                arr.put(new JSONObject().put("id", e.id).put("kind", e.kind).put("label", e.label)
                        .put("hint", e.hint).put("secret", e.secretValue));
            }
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(arr.toString().getBytes(StandardCharsets.UTF_8));
            String blob = Base64.getEncoder().encodeToString(iv) + ":" + Base64.getEncoder().encodeToString(ct);
            try (FileOutputStream out = new FileOutputStream(vaultFile, false)) {
                out.write(blob.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private String decryptFile() throws Exception {
        byte[] raw;
        try (FileInputStream in = new FileInputStream(vaultFile)) {
            raw = new byte[(int) Math.min(vaultFile.length(), 400_000)];
            int n = in.read(raw);
            if (n <= 0) return "";
            String s = new String(raw, 0, n, StandardCharsets.UTF_8);
            int sep = s.indexOf(':');
            if (sep <= 0) return "";
            byte[] iv = Base64.getDecoder().decode(s.substring(0, sep));
            byte[] ct = Base64.getDecoder().decode(s.substring(sep + 1));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return new String(c.doFinal(ct), StandardCharsets.UTF_8);
        }
    }
}
