package com.schoolmanagement.system;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.KeyEvent;
import android.widget.Toast;
import android.content.Intent;
import android.net.Uri;

public class MainActivity extends Activity {
    private static final String APP_URL = "https://script.google.com/macros/s/AKfycbxAOPIk76X9OkCljunjo7LlwtONWr5nvNywfHIZ6Emj1AnfeooJh2vCQXGFKuWeokI/exec";
    private WebView webView;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, android.os.Message resultMsg) {
                WebView.HitTestResult hit = view.getHitTestResult();
                String url = hit == null ? null : hit.getExtra();
                if (url != null) openInside(url);
                return false;
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return routeUrl(request.getUrl().toString());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) { return routeUrl(url); }
        });
        if (savedInstanceState == null) webView.loadUrl(APP_URL); else webView.restoreState(savedInstanceState);
    }

    private boolean routeUrl(String raw) {
        try {
            Uri u = Uri.parse(raw);
            String scheme = u.getScheme() == null ? "" : u.getScheme();
            if (scheme.equals("https") || scheme.equals("http")) {
                String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
                if (host.endsWith("google.com") || host.endsWith("googleusercontent.com") || host.endsWith("googleapis.com") || host.endsWith("script.google.com") || host.endsWith("gstatic.com")) {
                    openInside(raw); return true;
                }
                openInside(raw); return true;
            }
            if (scheme.equals("tel") || scheme.equals("mailto")) {
                startActivity(new Intent(Intent.ACTION_VIEW, u)); return true;
            }
        } catch (Exception e) { Toast.makeText(this, "এই লিংকটি খোলা যাচ্ছে না", Toast.LENGTH_SHORT).show(); }
        return true;
    }
    private void openInside(String url) { webView.loadUrl(url); }
    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed();
    }
    @Override protected void onSaveInstanceState(Bundle outState) { super.onSaveInstanceState(outState); if (webView != null) webView.saveState(outState); }
    @Override protected void onDestroy() { if (webView != null) { webView.destroy(); webView = null; } super.onDestroy(); }
}
