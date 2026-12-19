package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Store-Grouped Shopping Cart with per-store subtotals, checkout URL tracking, and post-order confirmation log.
 */
public final class CartManager {

    public static final class CartItem {
        public final String id;
        public final String store;
        public final String name;
        public int qty;
        public final double unitPrice;
        public final String url;

        public CartItem(String id, String store, String name, int qty, double unitPrice, String url) {
            this.id = id;
            this.store = store;
            this.name = name;
            this.qty = Math.max(1, qty);
            this.unitPrice = Math.max(0.0, unitPrice);
            this.url = url == null ? "" : url;
        }
    }

    private final File file;
    private final File ordersFile;

    public CartManager(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "cart.json");
        this.ordersFile = new File(baseDir, "orders.json");
    }

    public synchronized CartItem addItem(String store, String name, int qty, double unitPrice, String url) {
        List<CartItem> all = list();
        CartItem item = new CartItem("item-" + System.currentTimeMillis() + "-" + all.size(),
                store == null || store.trim().isEmpty() ? "General" : store.trim(),
                name, qty, unitPrice, url);
        all.add(item);
        save(all);
        return item;
    }

    public synchronized boolean removeItem(String id) {
        List<CartItem> all = list();
        boolean rem = all.removeIf(i -> i.id.equals(id));
        if (rem) save(all);
        return rem;
    }

    public synchronized void clear() {
        save(new ArrayList<>());
    }

    public synchronized Map<String, List<CartItem>> groupedByStore() {
        Map<String, List<CartItem>> map = new LinkedHashMap<>();
        for (CartItem i : list()) {
            map.computeIfAbsent(i.store, k -> new ArrayList<>()).add(i);
        }
        return map;
    }

    public synchronized Map<String, Double> storeSubtotals() {
        Map<String, Double> totals = new LinkedHashMap<>();
        for (Map.Entry<String, List<CartItem>> e : groupedByStore().entrySet()) {
            double sum = 0.0;
            for (CartItem i : e.getValue()) sum += i.unitPrice * i.qty;
            totals.put(e.getKey(), Math.round(sum * 100.0) / 100.0);
        }
        return totals;
    }

    public synchronized double grandTotal() {
        double sum = 0.0;
        for (double v : storeSubtotals().values()) sum += v;
        return Math.round(sum * 100.0) / 100.0;
    }

    public synchronized void recordOrderConfirmation(String store, String confirmationId, double amount) {
        List<String> orders = listOrders();
        orders.add(0, store + " | #" + confirmationId + " | $" + String.format("%.2f", amount));
        try {
            JSONArray arr = new JSONArray();
            for (String o : orders) arr.put(o);
            try (FileOutputStream out = new FileOutputStream(ordersFile, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    public synchronized List<String> listOrders() {
        List<String> out = new ArrayList<>();
        if (!ordersFile.isFile()) return out;
        try (FileInputStream in = new FileInputStream(ordersFile)) {
            byte[] b = new byte[(int) Math.min(ordersFile.length(), 100_000)];
            int n = in.read(b);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
        } catch (Exception ignored) {}
        return out;
    }

    public synchronized List<CartItem> list() {
        List<CartItem> out = new ArrayList<>();
        if (!file.isFile()) return out;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] b = new byte[(int) Math.min(file.length(), 150_000)];
            int n = in.read(b);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new CartItem(o.optString("id"), o.optString("store"), o.optString("name"),
                        o.optInt("qty", 1), o.optDouble("unitPrice", 0.0), o.optString("url")));
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void save(List<CartItem> items) {
        try {
            JSONArray arr = new JSONArray();
            for (CartItem i : items) {
                arr.put(new JSONObject().put("id", i.id).put("store", i.store).put("name", i.name)
                        .put("qty", i.qty).put("unitPrice", i.unitPrice).put("url", i.url));
            }
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
