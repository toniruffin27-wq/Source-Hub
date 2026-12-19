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
 * Native Do Not Call (DNC) enforcement + structured call/triage log.
 */
public final class CallManager {
    private final File dncFile;
    private final File logFile;

    public CallManager(File baseDir) {
        baseDir.mkdirs();
        this.dncFile = new File(baseDir, "dnc-list.json");
        this.logFile = new File(baseDir, "call-log.json");
    }

    public static String normalize(String number) {
        if (number == null) return "";
        return number.replaceAll("[^0-9+]", "");
    }

    public synchronized boolean addDnc(String number) {
        String norm = normalize(number);
        if (norm.isEmpty()) return false;
        List<String> list = listDnc();
        if (!list.contains(norm)) {
            list.add(norm);
            saveStrings(dncFile, list);
        }
        return true;
    }

    public synchronized boolean removeDnc(String number) {
        String norm = normalize(number);
        List<String> list = listDnc();
        boolean rem = list.remove(norm);
        if (rem) saveStrings(dncFile, list);
        return rem;
    }

    public synchronized boolean isBlocked(String number) {
        String norm = normalize(number);
        if (norm.isEmpty()) return true;
        return listDnc().contains(norm);
    }

    public synchronized List<String> listDnc() {
        List<String> out = new ArrayList<>();
        if (!dncFile.isFile()) return out;
        try (FileInputStream in = new FileInputStream(dncFile)) {
            byte[] b = new byte[(int) Math.min(dncFile.length(), 100_000)];
            int n = in.read(b);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
        } catch (Exception ignored) {}
        return out;
    }

    public synchronized void recordCallNote(String number, String notes, String outcome) {
        List<String> logs = listCallNotes();
        logs.add(0, normalize(number) + " [" + outcome + "] " + notes);
        while (logs.size() > 100) logs.remove(logs.size() - 1);
        saveStrings(logFile, logs);
    }

    public synchronized List<String> listCallNotes() {
        List<String> out = new ArrayList<>();
        if (!logFile.isFile()) return out;
        try (FileInputStream in = new FileInputStream(logFile)) {
            byte[] b = new byte[(int) Math.min(logFile.length(), 100_000)];
            int n = in.read(b);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
        } catch (Exception ignored) {}
        return out;
    }

    private void saveStrings(File f, List<String> list) {
        try {
            JSONArray arr = new JSONArray();
            for (String s : list) arr.put(s);
            try (FileOutputStream out = new FileOutputStream(f, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
