package com.source.hub;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class BrowserActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String url = getIntent().getStringExtra("url");
        if (url == null || !url.startsWith("https://")) {
            finish();
            return;
        }
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        Button back = new Button(this);
        back.setText("Back to Source Hub");
        back.setOnClickListener(v -> finish());
        column.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        WebView page = new WebView(this);
        WebSettings settings = page.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        page.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String next = request.getUrl().toString();
                if (!next.startsWith("https://")) return true;
                note(next);
                return false;
            }
        });
        column.addView(page, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                1f));
        setContentView(column);
        note(url);
        page.loadUrl(url);
    }

    private void note(String url) {
        try {
            File dir = new File(getFilesDir(), "hub");
            dir.mkdirs();
            File log = new File(dir, "visited.txt");
            FileOutputStream out = new FileOutputStream(log, true);
            out.write((url + "\n").getBytes(StandardCharsets.UTF_8));
            out.close();
            File last = new File(dir, "last-url.txt");
            FileOutputStream one = new FileOutputStream(last, false);
            one.write(url.getBytes(StandardCharsets.UTF_8));
            one.close();
        } catch (Exception ignored) {
        }
    }
}
