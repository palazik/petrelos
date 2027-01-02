// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import android.graphics.Bitmap;

public class WebViewClient {
    public static final int ERROR_UNKNOWN = -1, ERROR_HOST_LOOKUP = -2, ERROR_UNSUPPORTED_AUTH_SCHEME = -3,
        ERROR_AUTHENTICATION = -4, ERROR_PROXY_AUTHENTICATION = -5, ERROR_CONNECT = -6, ERROR_IO = -7, ERROR_TIMEOUT = -8,
        ERROR_REDIRECT_LOOP = -9, ERROR_UNSUPPORTED_SCHEME = -10, ERROR_FAILED_SSL_HANDSHAKE = -11, ERROR_BAD_URL = -12,
        ERROR_FILE = -13, ERROR_FILE_NOT_FOUND = -14, ERROR_TOO_MANY_REQUESTS = -15, ERROR_UNSAFE_RESOURCE = -16,
        SAFE_BROWSING_THREAT_UNKNOWN = 0, SAFE_BROWSING_THREAT_MALWARE = 1, SAFE_BROWSING_THREAT_PHISHING = 2,
        SAFE_BROWSING_THREAT_UNWANTED_SOFTWARE = 3, SAFE_BROWSING_THREAT_BILLING = 4;
    public WebViewClient() {}
    public boolean shouldOverrideUrlLoading(WebView view, String url) { return false; }
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { return shouldOverrideUrlLoading(view, request.getUrl().toString()); }
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) { return shouldInterceptRequest(view, request.getUrl().toString()); }
    public WebResourceResponse shouldInterceptRequest(WebView view, String url) { return null; }
    public void onReceivedError(WebView view, int code, String text, String url) {}
    public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) { if (request.isForMainFrame()) onReceivedError(view, error.getErrorCode(), error.getDescription().toString(), request.getUrl().toString()); }
    public void onReceivedSslError(WebView view, SslErrorHandler handler, android.net.http.SslError error) { handler.cancel(); }
    public void onPageStarted(android.webkit.WebView a, String b, android.graphics.Bitmap c) {}
    public void onPageFinished(android.webkit.WebView a, String b) {}
    public void onLoadResource(android.webkit.WebView a, String b) {}
    public void onPageCommitVisible(android.webkit.WebView a, String b) {}
    public void onTooManyRedirects(android.webkit.WebView a, android.os.Message b, android.os.Message c) {}
    public void onReceivedHttpError(android.webkit.WebView a, android.webkit.WebResourceRequest b, android.webkit.WebResourceResponse c) {}
    public void onFormResubmission(android.webkit.WebView a, android.os.Message b, android.os.Message c) {}
    public void doUpdateVisitedHistory(android.webkit.WebView a, String b, boolean c) {}
    public void onReceivedHttpAuthRequest(android.webkit.WebView a, android.webkit.HttpAuthHandler b, String c, String d) {}
    public boolean shouldOverrideKeyEvent(android.webkit.WebView a, android.view.KeyEvent b) { return false; }
    public void onUnhandledKeyEvent(android.webkit.WebView a, android.view.KeyEvent b) {}
    public void onUnhandledInputEvent(android.webkit.WebView a, android.view.InputEvent b) {}
    public void onScaleChanged(android.webkit.WebView a, float b, float c) {}
    public void onReceivedLoginRequest(android.webkit.WebView a, String b, String c, String d) {}
    public boolean onRenderProcessGone(android.webkit.WebView a, android.webkit.RenderProcessGoneDetail b) { return false; }
    public void onSafeBrowsingHit(WebView view, WebResourceRequest request, int threat, SafeBrowsingResponse answer) { answer.showInterstitial(true); }
}
