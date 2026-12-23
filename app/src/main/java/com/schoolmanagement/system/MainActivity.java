
package com.schoolmanagement.system;

import android.app.Activity;
import android.os.Bundle;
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
            "https://script.google.com/macros/s/AKfycbxAOPIk76X9OkCljunjo7LlwtONWr5nvNywfHIZ6Emj1AnfeooJh2vCQXGFKuWeokI/exec";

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

        webView.setWebChromeClient(new WebChromeClient());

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

        // পুরোনো পেজের Cache ও History পরিষ্কার
        webView.clearCache(true);
        webView.clearHistory();

        // পুরোনো WebView state Restore না করে নতুন URL খুলবে
        webView.loadUrl(APP_URL);
    }

    private boolean routeUrl(String raw) {
        try {
            Uri u = Uri.parse(raw);
            String scheme = u.getScheme() == null
                    ? ""
                    : u.getScheme();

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
