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
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import android.content.Intent;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private static final String APP_URL =
            "https://script.google.com/macros/s/AKfycbxol54-pS-fLkaqb1JmzhVGdDe80D34-5FK5jp3R8F79K9-SbZFTXNSvIJC3Z2Fp5Fvbw/exec";

    private WebView webView;
    private volatile String pendingAutoFillJson = "";

    private class AutoFillBridge {
        @JavascriptInterface
        public void prepareAutoFill(String json) {
            runOnUiThread(() -> {
                if (!isTrustedAppPage()) {
                    Toast.makeText(MainActivity.this,
                            "AutoFill data শুধু School Management থেকে সেট করা যাবে",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    JSONArray arr = new JSONArray(json);
                    if (arr.length() > 200) {
                        throw new IllegalArgumentException("Too many fields");
                    }
                    // Accept only selector + explicit value mappings.
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.getJSONObject(i);
                        String selector = item.optString("selector", "").trim();
                        if (selector.isEmpty() || selector.length() > 500) {
                            throw new IllegalArgumentException("Invalid selector");
                        }
                    }
                    pendingAutoFillJson = arr.toString();
                    Toast.makeText(MainActivity.this,
                            "AutoFill প্রস্তুত হয়েছে। Website খুললে তথ্য বসবে।",
                            Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    pendingAutoFillJson = "";
                    Toast.makeText(MainActivity.this,
                            "AutoFill Mapping সঠিক নয়",
                            Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private boolean isTrustedAppPage() {
        if (webView == null || webView.getUrl() == null) return false;
        Uri u = Uri.parse(webView.getUrl());
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
        return host.equals("script.google.com")
                || host.endsWith(".googleusercontent.com");
    }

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

        // The bridge accepts data only while the trusted School Management page is active.
        webView.addJavascriptInterface(new AutoFillBridge(), "AndroidAutoFill");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(
                    WebView view,
                    boolean isDialog,
                    boolean isUserGesture,
                    Message resultMsg) {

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
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return routeUrl(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                applyPendingAutoFill();
            }
        });

        webView.clearCache(true);
        webView.clearHistory();
        webView.loadUrl(APP_URL);
    }

    private void applyPendingAutoFill() {
        final String payload = pendingAutoFillJson;
        if (payload == null || payload.isEmpty() || webView == null) return;

        // Never inject the payload back into the School Management origin.
        if (isTrustedAppPage()) return;

        pendingAutoFillJson = "";
        String js =
                "(function(){"
                + "var rows=" + JSONObject.quote(payload) + ";"
                + "try{rows=JSON.parse(rows);}catch(e){return 'bad-json';}"
                + "var done=0,missing=[];"
                + "rows.forEach(function(m){"
                + "try{var el=document.querySelector(m.selector);"
                + "if(!el){missing.push(m.selector);return;}"
                + "var v=(m.value==null?'':String(m.value));"
                + "var t=(m.type||el.type||'text').toLowerCase();"
                + "if(t==='checkbox'){el.checked=(v==='true'||v==='1'||v==='yes');}"
                + "else if(t==='radio'){"
                + "document.querySelectorAll(m.selector).forEach(function(r){"
                + "r.checked=(String(r.value)===v);});"
                + "}else{el.value=v;}"
                + "el.dispatchEvent(new Event('input',{bubbles:true}));"
                + "el.dispatchEvent(new Event('change',{bubbles:true}));"
                + "done++;"
                + "}catch(e){missing.push(m.selector);}"
                + "});"
                + "return 'filled:'+done+';missing:'+missing.length;"
                + "})();";
        webView.evaluateJavascript(js, result -> {
            Toast.makeText(MainActivity.this,
                    "AutoFill ফলাফল: " + result,
                    Toast.LENGTH_LONG).show();
        });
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
            Toast.makeText(this, "এই লিংকটি খোলা যাচ্ছে না",
                    Toast.LENGTH_SHORT).show();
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
            webView.removeJavascriptInterface("AndroidAutoFill");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
