package com.source.hub;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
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

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WebView web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setDatabaseEnabled(true);
        web.addJavascriptInterface(new Hub(), "Hub");
        web.loadUrl("file:///android_asset/www/index.html");
        setContentView(web);
    }

    public class Hub {
        @JavascriptInterface
        public void open(String url) {
            if (url == null) return;
            boolean allowed = url.startsWith("https://github.com/toniruffin27-wq/")
                    || url.startsWith("https://raw.githubusercontent.com/toniruffin27-wq/")
                    || url.startsWith("https://cdn.jsdelivr.net/gh/toniruffin27-wq/");
            if (!allowed) return;
            final String target = url;
            runOnUiThread(() -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target))));
        }

        @JavascriptInterface
        public String github(String method, String path, String token, String body) {
            if (path == null || !path.startsWith("/") || path.contains("..") || path.contains("://")) {
                return "{\"ok\":false,\"error\":\"bad path\"}";
            }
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
    }
}
