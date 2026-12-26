package com.schoolmanagement.system;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private static final String APP_URL =
            "https://script.google.com/macros/s/AKfycbxol54-pS-fLkaqb1JmzhVGdDe80D34-5FK5jp3R8F79K9-SbZFTXNSvIJC3Z2Fp5Fvbw/exec";

    private WebView webView;
    private WebView adminWebView;
    private WebView externalWebView;
    private FrameLayout rootLayout;
    private volatile String pendingAutoFillJson = "";
    private volatile String pendingAutoFillHost = "";
    private boolean visualMappingActive = false;
    private String visualTargetHost = "";
    private String visualTargetUrl = "";
    private JSONArray visualSources = new JSONArray();
    private JSONArray visualMappings = new JSONArray();
    private JSONArray pendingVisualResult = null;
    private volatile String pendingVisualToken = "";
    private final Handler visualMappingHandler = new Handler(Looper.getMainLooper());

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


        @JavascriptInterface
        public void prepareAutoFillForSite(String json, String targetUrl) {
            runOnUiThread(() -> {
                if (!isTrustedAppPage()) return;
                try {
                    Uri target = Uri.parse(targetUrl);
                    String scheme = target.getScheme() == null ? "" : target.getScheme().toLowerCase();
                    String host = target.getHost() == null ? "" : target.getHost().toLowerCase();
                    if (!"https".equals(scheme) || host.isEmpty()
                            || host.equals("script.google.com")
                            || host.endsWith(".googleusercontent.com")) {
                        throw new IllegalArgumentException("Invalid target");
                    }
                    JSONArray arr = new JSONArray(json);
                    if (arr.length() > 200) throw new IllegalArgumentException("Too many fields");
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject item = arr.getJSONObject(i);
                        String selector = item.optString("selector", "").trim();
                        if (selector.isEmpty() || selector.length() > 500) {
                            throw new IllegalArgumentException("Invalid selector");
                        }
                    }
                    pendingAutoFillJson = arr.toString();
                    pendingAutoFillHost = host;
                    Toast.makeText(MainActivity.this,
                            "AutoFill প্রস্তুত হয়েছে। নির্দিষ্ট Website খুললে তথ্য বসবে।",
                            Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    pendingAutoFillJson = "";
                    pendingAutoFillHost = "";
                    Toast.makeText(MainActivity.this,
                            "AutoFill Mapping বা Website URL সঠিক নয়",
                            Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void openWebsite(String targetUrl) {
            runOnUiThread(() -> {
                // Only the authenticated School Management page may request an external site.
                if (!isTrustedAppPage()) return;
                try {
                    Uri target = Uri.parse(targetUrl);
                    String scheme = target.getScheme() == null ? "" : target.getScheme().toLowerCase();
                    String host = target.getHost() == null ? "" : target.getHost().toLowerCase();
                    if (!"https".equals(scheme) || host.isEmpty()
                            || host.equals("script.google.com")
                            || host.endsWith(".googleusercontent.com")) {
                        throw new IllegalArgumentException("Invalid target");
                    }

                    // A normal Open / Visit uses the same preserved-Admin-WebView
                    // route as Visual Mapping, but does not enable the field picker.
                    visualMappingActive = false;
                    visualTargetHost = "";
                    visualTargetUrl = "";
                    visualMappings = new JSONArray();
                    pendingVisualResult = null;
                    pendingVisualToken = "";

                    if (adminWebView != null && externalWebView != null) {
                        externalWebView.loadUrl(targetUrl);
                    } else {
                        openVisualWebsiteInSeparateView(targetUrl);
                    }
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this,
                            "Website URL সঠিক নয়। HTTPS URL দিন।", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void startVisualMapping(String targetUrl, String sourcesJson) {
            runOnUiThread(() -> {
                if (!isTrustedAppPage()) return;
                try {
                    Uri target = Uri.parse(targetUrl);
                    String scheme = target.getScheme() == null ? "" : target.getScheme().toLowerCase();
                    String host = target.getHost() == null ? "" : target.getHost().toLowerCase();
                    if (!"https".equals(scheme) || host.isEmpty()
                            || host.equals("script.google.com")
                            || host.endsWith(".googleusercontent.com")) {
                        Toast.makeText(MainActivity.this,
                                "একটি বৈধ HTTPS Website URL দিন", Toast.LENGTH_LONG).show();
                        return;
                    }
                    JSONArray src = new JSONArray(sourcesJson);
                    if (src.length() == 0 || src.length() > 200) {
                        throw new IllegalArgumentException("Invalid sources");
                    }
                    visualSources = src;
                    visualMappings = new JSONArray();
                    visualTargetHost = host;
                    visualTargetUrl = targetUrl;
                    visualMappingActive = true;
                    pendingVisualResult = null;
                    pendingVisualToken = "";
                    openVisualWebsiteInSeparateView(targetUrl);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this,
                            "Visual Mapping শুরু করা যায়নি। Website URL ও Source পরীক্ষা করুন।",
                            Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void saveVisualMapping(String selector, String source, String fieldType) {
            runOnUiThread(() -> {
                if (!isVisualTargetPage()) return;
                try {
                    String safeSelector = selector == null ? "" : selector.trim();
                    String safeSource = source == null ? "" : source.trim();
                    String safeType = fieldType == null ? "text" : fieldType.trim().toLowerCase();
                    if (safeSelector.isEmpty() || safeSelector.length() > 500 || safeSource.isEmpty()) return;

                    boolean allowedSource = false;
                    for (int i = 0; i < visualSources.length(); i++) {
                        JSONObject s = visualSources.optJSONObject(i);
                        if (s != null && safeSource.equals(s.optString("value"))) {
                            allowedSource = true;
                            break;
                        }
                    }
                    if (!allowedSource) return;

                    JSONObject item = new JSONObject();
                    item.put("selector", safeSelector);
                    item.put("source", safeSource);
                    item.put("fieldType", safeType);
                    item.put("required", true);
                    visualMappings.put(item);

                    Toast.makeText(MainActivity.this,
                            "Mapping যোগ হয়েছে: " + visualMappings.length(),
                            Toast.LENGTH_SHORT).show();
                } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void visualMappingAck(String token, boolean ok, String detail) {
            runOnUiThread(() -> {
                if (token == null || !token.equals(pendingVisualToken)) return;
                if (ok) {
                    pendingVisualResult = null;
                    pendingVisualToken = "";
                    Toast.makeText(MainActivity.this,
                            "Visual Mapping Dashboard-এ এসেছে। এখন Save Website চাপুন।",
                            Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void finishVisualMapping() {
            runOnUiThread(() -> {
                if (!visualMappingActive) {
                    Toast.makeText(MainActivity.this,
                            "Visual Mapping চালু নেই। আবার Visual Mapping শুরু করুন।",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                if (externalWebView == null || externalWebView.getUrl() == null) {
                    Toast.makeText(MainActivity.this,
                            "Website WebView পাওয়া যায়নি। Admin পেজে ফিরে যান।",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                Uri current = Uri.parse(externalWebView.getUrl());
                String scheme = current.getScheme() == null ? "" : current.getScheme().toLowerCase();
                String host = current.getHost() == null ? "" : current.getHost().toLowerCase();
                if (!"https".equals(scheme) || visualTargetHost.isEmpty()
                        || !visualTargetHost.equals(host)) {
                    Toast.makeText(MainActivity.this,
                            "Website URL পরিবর্তিত হয়েছে। Mapping নিরাপত্তার কারণে পাঠানো হয়নি।",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                pendingVisualResult = visualMappings;
                Toast.makeText(MainActivity.this,
                        pendingVisualResult.length() + "টি Mapping Admin Dashboard-এ পাঠানো হচ্ছে...",
                        Toast.LENGTH_SHORT).show();

                visualMappingActive = false;
                visualTargetHost = "";
                visualTargetUrl = "";
                // Keep the Admin WebView alive in the background and restore it
                // without reloading, so its authenticated dashboard state survives.
                returnToAdminWebView();
            });
        }
    }

    private boolean isVisualTargetPage() {
        // Always validate against the dedicated external WebView. The mutable
        // webView reference can change during navigation/redirects.
        if (!visualMappingActive || externalWebView == null || externalWebView.getUrl() == null) {
            return false;
        }
        Uri current = Uri.parse(externalWebView.getUrl());
        String scheme = current.getScheme() == null ? "" : current.getScheme().toLowerCase();
        String host = current.getHost() == null ? "" : current.getHost().toLowerCase();
        return "https".equals(scheme)
                && !visualTargetHost.isEmpty()
                && visualTargetHost.equals(host);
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

        rootLayout = new FrameLayout(this);
        webView = new WebView(this);
        rootLayout.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(rootLayout);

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
                if (isVisualTargetPage()) {
                    injectVisualMappingPicker();
                } else if (isTrustedAppPage()) {
                    deliverVisualMappingResult();
                } else {
                    applyPendingAutoFill();
                }
            }
        });

        webView.clearCache(true);
        webView.clearHistory();
        webView.loadUrl(APP_URL);
    }


    private void openVisualWebsiteInSeparateView(String targetUrl) {
        if (webView == null || rootLayout == null) return;
        // Preserve the authenticated School Management WebView exactly as it is.
        adminWebView = webView;
        adminWebView.setVisibility(View.GONE);

        externalWebView = new WebView(this);
        WebSettings settings = externalWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(externalWebView, true);
        externalWebView.addJavascriptInterface(new AutoFillBridge(), "AndroidAutoFill");

        externalWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog,
                                          boolean isUserGesture, Message resultMsg) {
                final WebView popup = new WebView(MainActivity.this);
                WebSettings ps = popup.getSettings();
                ps.setJavaScriptEnabled(true);
                ps.setDomStorageEnabled(true);
                ps.setSupportMultipleWindows(true);
                ps.setJavaScriptCanOpenWindowsAutomatically(true);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        openInMainWebView(req.getUrl().toString());
                        return true;
                    }
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, String url) {
                        openInMainWebView(url);
                        return true;
                    }
                    @Override
                    public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                        if (url != null && !"about:blank".equals(url)) {
                            openInMainWebView(url);
                            v.stopLoading();
                        }
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }
        });

        externalWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return routeUrl(request.getUrl().toString());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return routeUrl(url);
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (isVisualTargetPage()) injectVisualMappingPicker();
                else applyPendingAutoFill();
            }
        });

        rootLayout.addView(externalWebView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        webView = externalWebView;
        webView.loadUrl(targetUrl);
    }

    private void returnToAdminWebView() {
        // Never reload APP_URL here: that starts a fresh login page and loses
        // the in-memory Admin Dashboard session.
        if (adminWebView == null || rootLayout == null) {
            Toast.makeText(this,
                    "Admin Dashboard-এর আগের পেজটি পাওয়া যায়নি। Login পেজ রিলোড করা হয়নি।",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (externalWebView != null) {
            rootLayout.removeView(externalWebView);
            externalWebView.removeJavascriptInterface("AndroidAutoFill");
            externalWebView.destroy();
            externalWebView = null;
        }
        webView = adminWebView;
        adminWebView = null;
        webView.setVisibility(View.VISIBLE);
        webView.bringToFront();
        deliverVisualMappingResult();
    }

    private void injectVisualMappingPicker() {
        if (!isVisualTargetPage() || externalWebView == null) return;
        try {
            StringBuilder opts = new StringBuilder("[");
            for (int i = 0; i < visualSources.length(); i++) {
                JSONObject s = visualSources.optJSONObject(i);
                if (s == null) continue;
                if (opts.length() > 1) opts.append(",");
                opts.append("{value:")
                    .append(JSONObject.quote(s.optString("value")))
                    .append(",label:")
                    .append(JSONObject.quote(s.optString("label")))
                    .append("}");
            }
            opts.append("]");
            String js =
                "(function(){try{if(window.__smsVisualPickerInstalled)return;window.__smsVisualPickerInstalled=true;" +
                "var sources=" + opts + ";var picked=null;" +
                "var bar=document.createElement('div');bar.id='__smsVisualPickerBar';" +
                "bar.style.cssText='position:fixed;z-index:2147483647;left:8px;right:8px;bottom:8px;background:#10243a;color:white;padding:12px;border-radius:12px;font:14px Arial;box-shadow:0 4px 20px #0008';" +
                "bar.innerHTML='<div style=\"font-weight:bold;margin-bottom:8px\">Visual AutoFill Mapping — যেকোনো সাধারণ Form Field</div><div id=\"__smsPickedLabel\" style=\"margin:6px 0;color:#dbeafe\">প্রথমে ঘর নির্বাচন করুন চাপুন</div><select id=\"__smsSource\" style=\"width:100%;padding:9px;margin:4px 0\"></select><div style=\"display:flex;gap:8px;margin-top:8px\"><button id=\"__smsPick\" style=\"flex:1;padding:10px\">ঘর নির্বাচন করুন</button><button id=\"__smsAdd\" style=\"flex:1;padding:10px\">Mapping যোগ করুন</button><button id=\"__smsFinish\" style=\"flex:1;padding:10px\">শেষ / Save-এ ফিরুন</button></div>';" +
                "document.body.appendChild(bar);var sel=bar.querySelector('#__smsSource');" +
                "sources.forEach(function(s){var o=document.createElement('option');o.value=s.value;o.textContent=s.label;sel.appendChild(o)});" +
                "function cssEsc(v){if(window.CSS&&CSS.escape)return CSS.escape(v);return String(v).replace(/[^a-zA-Z0-9_-]/g,function(c){return '\\\\'+c})}" +
                "function selectorFor(el){if(el.id){var q='#'+cssEsc(el.id);if(document.querySelectorAll(q).length===1)return q;}" +
                "if(el.name){var q=el.tagName.toLowerCase()+'[name=\"'+String(el.name).replace(/\\\\/g,'\\\\\\\\').replace(/\"/g,'\\\\\"')+'\"]';if(document.querySelectorAll(q).length===1)return q;}" +
                "var parts=[],n=el;while(n&&n.nodeType===1&&n!==document.body){var tag=n.tagName.toLowerCase(),i=1,p=n;while((p=p.previousElementSibling))if(p.tagName.toLowerCase()===tag)i++;parts.unshift(tag+':nth-of-type('+i+')');n=n.parentElement;}return 'body>'+parts.join('>');}" +
                "function isField(el){return el&&(/^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName)||el.isContentEditable||el.getAttribute('role')==='textbox'||el.getAttribute('role')==='combobox');}" +
                "var picking=false;var pickBtn=bar.querySelector('#__smsPick');pickBtn.onclick=function(){picking=!picking;pickBtn.textContent=picking?'নির্বাচন বন্ধ করুন':'ঘর নির্বাচন করুন';bar.querySelector('#__smsPickedLabel').textContent=picking?'এখন ওয়েবসাইটের Form Field-এ একবার চাপুন':'নির্বাচন বন্ধ';};" +
                "document.addEventListener('pointerdown',function(e){if(bar.contains(e.target)||!picking)return;var el=e.target.closest&&e.target.closest('input,textarea,select,[contenteditable=\"true\"],[role=\"textbox\"],[role=\"combobox\"]');if(!isField(el))return;e.preventDefault();e.stopPropagation();if(e.stopImmediatePropagation)e.stopImmediatePropagation();picking=false;pickBtn.textContent='ঘর নির্বাচন করুন';picked=el;document.querySelectorAll('[data-sms-picked=\"1\"]').forEach(function(x){x.removeAttribute('data-sms-picked');x.style.outline=''});el.setAttribute('data-sms-picked','1');el.style.outline='3px solid #f59e0b';bar.querySelector('#__smsPickedLabel').textContent='নির্বাচিত: '+selectorFor(el)+' ('+(el.tagName||'').toLowerCase()+')';},{capture:true});" +
                "bar.querySelector('#__smsAdd').onclick=function(){if(!picked){alert('আগে Form-এর একটি ঘরে ক্লিক করুন');return;}var type=picked.tagName.toLowerCase()==='select'?'select':(picked.type||picked.tagName.toLowerCase());if(type==='')type='text';AndroidAutoFill.saveVisualMapping(selectorFor(picked),sel.value,type);};" +
                "bar.querySelector('#__smsFinish').onclick=function(){AndroidAutoFill.finishVisualMapping();};" +
                "}catch(e){console.log('Visual mapping error',e);}})();";
            externalWebView.evaluateJavascript(js, null);
        } catch (Exception e) {
            Toast.makeText(this, "Visual Mapping bar দেখানো যায়নি: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void deliverVisualMappingResult() {
        if (pendingVisualToken.isEmpty()) {
            pendingVisualToken = java.util.UUID.randomUUID().toString();
        }
        deliverVisualMappingResult(0);
    }

    // Apps Script HtmlService content can be hosted in a cross-origin iframe.
    // Send to the iframe with postMessage; its ACK is forwarded through the
    // Android bridge instead of looking for the callback on the outer page.
    private void deliverVisualMappingResult(final int attempt) {
        if (pendingVisualResult == null || webView == null || pendingVisualToken.isEmpty()) return;
        if (attempt > 20) {
            Toast.makeText(this,
                    "Mapping iframe থেকে নিশ্চিতকরণ আসেনি। Dashboard-এর iframe পরীক্ষা প্রয়োজন।",
                    Toast.LENGTH_LONG).show();
            return;
        }

        final String token = pendingVisualToken;
        final String tokenJs = JSONObject.quote(token);
        final String payload = JSONObject.quote(pendingVisualResult.toString());
        final String script =
                "(function(){try{" +
                "var token=" + tokenJs + ",payload=" + payload + ";" +
                "window.__smsVisualPendingToken=token;" +
                "if(!window.__smsVisualAckListener){window.__smsVisualAckListener=function(event){" +
                "var d=event.data;if(!d||d.type!=='SMS_VISUAL_MAPPING_ACK'||d.token!==window.__smsVisualPendingToken)return;" +
                "if(window.AndroidAutoFill&&typeof window.AndroidAutoFill.visualMappingAck==='function')" +
                "window.AndroidAutoFill.visualMappingAck(d.token,!!d.ok,String(d.detail||''));" +
                "};window.addEventListener('message',window.__smsVisualAckListener);}" +
                "var frames=0,iframes=document.querySelectorAll('iframe');" +
                "for(var i=0;i<iframes.length;i++){try{iframes[i].contentWindow.postMessage({" +
                "type:'SMS_VISUAL_MAPPING_RESULT',token:token,payload:payload},'*');frames++;}catch(e){}}" +
                "return JSON.stringify({sent:frames,url:String(location.href),ready:String(document.readyState)});" +
                "}catch(e){return JSON.stringify({error:String(e&&e.message||e)});}})();";

        try {
            webView.evaluateJavascript(script, value -> {
                if (pendingVisualResult == null || !token.equals(pendingVisualToken)) return;
                if (attempt < 20) {
                    visualMappingHandler.postDelayed(
                            () -> deliverVisualMappingResult(attempt + 1), 500);
                }
            });
        } catch (Exception e) {
            if (attempt < 20) {
                visualMappingHandler.postDelayed(
                        () -> deliverVisualMappingResult(attempt + 1), 500);
            } else {
                Toast.makeText(this,
                        "Mapping পাঠাতে সমস্যা: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void applyPendingAutoFill() {
        final String payload = pendingAutoFillJson;
        if (payload == null || payload.isEmpty() || webView == null) return;

        // Never inject the payload back into the School Management origin.
        if (isTrustedAppPage()) return;
        Uri current = Uri.parse(webView.getUrl() == null ? "" : webView.getUrl());
        String currentHost = current.getHost() == null ? "" : current.getHost().toLowerCase();
        if (pendingAutoFillHost.isEmpty() || !pendingAutoFillHost.equals(currentHost)) return;

        pendingAutoFillJson = "";
        pendingAutoFillHost = "";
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

    // A single handler is used by both the Android navigation key and
    // the framework back callback. It first navigates WebView history.
    private void handleAndroidBack() {
        if (webView == null) {
            finish();
            return;
        }

        // While the separate Website WebView is open, always restore the
        // preserved Admin WebView. Do not depend on the mutable webView pointer.
        if (adminWebView != null && externalWebView != null) {
            pendingVisualResult = visualMappings;
            visualMappingActive = false;
            visualTargetHost = "";
            visualTargetUrl = "";
            returnToAdminWebView();
            return;
        }

        // Do not navigate the preserved Admin WebView's browser history here.
        // Apps Script may have redirect/history entries that lead back to the
        // Admin Login page. The external Website Back action is handled above.
        Toast.makeText(this, "Admin Dashboard খোলা আছে", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        handleAndroidBack();
    }

    @Override
    protected void onDestroy() {
        if (externalWebView != null) {
            externalWebView.removeJavascriptInterface("AndroidAutoFill");
            externalWebView.destroy();
            externalWebView = null;
        }
        if (adminWebView != null) {
            adminWebView.removeJavascriptInterface("AndroidAutoFill");
            adminWebView.destroy();
            adminWebView = null;
        }
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidAutoFill");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
