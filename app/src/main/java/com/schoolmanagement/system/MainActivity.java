package com.schoolmanagement.system;

import android.app.Activity;
import android.os.Bundle;
import android.os.Message;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.CookieManager;
import android.widget.Toast;
import android.content.Intent;
import android.net.Uri;

public class MainActivity extends Activity {

    private static final String APP_URL =
            "https://script.google.com/macros/s/AKfycbxol54-pS-fLkaqb1JmzhVGdDe80D34-5FK5jp3R8F79K9-SbZFTXNSvIJC3Z2Fp5Fvbw/exec";

    private WebView webView;

    @Override
    public void onCreate(Bundle savedInstanceState) {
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

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(
                    WebView view,
                    boolean isDialog,
                    boolean isUserGesture,
                    Message resultMsg) {

                // Handle target="_blank" and window.open() links
                final WebView popupWebView = new WebView(MainActivity.this);
                WebSettings popupSettings = popupWebView.getSettings();
                popupSettings.setJavaScriptEnabled(true);
                popupSettings.setDomStorageEnabled(true);
                popupSettings.setSupportMultipleWindows(true);
                popupSettings.setJavaScriptCanOpenWindowsAutomatically(true);

                popupWebView.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(
                            WebView view, WebResourceRequest request) {
                        openInMainWebView(request.getUrl().toString());
                        return true;
                    }

                    @Override
                    public boolean shouldOverrideUrlLoading(WebView view, String url) {
                        openInMainWebView(url);
                        return true;
                    }

                    @Override
                    public void onPageStarted(WebView view, String url,
                                              android.graphics.Bitmap favicon) {
                        if (url != null && !"about:blank".equals(url)) {
                            openInMainWebView(url);
                            view.stopLoading();
                        }
                    }
                });

                WebView.WebViewTransport transport =
                        (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popupWebView);
                resultMsg.sendToTarget();
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    WebResourceRequest request) {
                return routeUrl(request.getUrl().toString());
            }

            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    String url) {
                return routeUrl(url);
            }
        });

        webView.clearCache(true);
        webView.clearHistory();
        webView.loadUrl(APP_URL);
    }

    private void openInMainWebView(String raw) {
        if (webView != null && raw != null && !raw.isEmpty()
                && !"about:blank".equals(raw)) {
            runOnUiThread(() -> webView.loadUrl(raw));
        }
    }

    private boolean routeUrl(String raw) {
        try {
            Uri u = Uri.parse(raw);
            String scheme = u.getScheme() == null ? "" : u.getScheme();

            if (scheme.equals("https") || scheme.equals("http")) {
                webView.loadUrl(raw);
                return true;
            }

            if (scheme.equals("tel") || scheme.equals("mailto")) {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
                return true;
            }
        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "এই লিংকটি খোলা যাচ্ছে না",
                    Toast.LENGTH_SHORT
            ).show();
        }
        return true;
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
