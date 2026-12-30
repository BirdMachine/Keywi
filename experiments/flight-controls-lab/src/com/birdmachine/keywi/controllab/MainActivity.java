package com.birdmachine.keywi.controllab;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Standalone local-only lab. No keyboard service, permissions, or external WebView pages. */
public final class MainActivity extends Activity {
    private WebView lab;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(28, 33, 64));
        getWindow().setNavigationBarColor(Color.rgb(249, 229, 215));
        lab = new WebView(this);
        lab.setBackgroundColor(Color.rgb(249, 229, 215));
        lab.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings = lab.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setBlockNetworkLoads(true);
        settings.setDomStorageEnabled(false);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportZoom(false);
        WebView.setWebContentsDebuggingEnabled(false);
        lab.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true; // All user navigation stays in the in-memory document.
            }
        });
        setContentView(lab);
        try {
            lab.loadDataWithBaseURL("https://appassets.androidplatform.net/", readBundledHtml(), "text/html", "UTF-8", null);
        } catch (IOException e) {
            TextView message = new TextView(this);
            message.setText("The lab's bundled HTML could not be loaded. Reinstall this demo.");
            setContentView(message);
        }
    }

    private String readBundledHtml() throws IOException {
        try (InputStream in = getAssets().open("index.html");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (lab != null) lab.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (lab != null) lab.onResume();
    }

    @Override protected void onDestroy() {
        if (lab != null) lab.destroy();
        super.onDestroy();
    }
}
