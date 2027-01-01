// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import java.util.HashMap;

/** Keeps them while the app runs. */
public class CookieManager {
    private static final CookieManager ONLY = new CookieManager();
    private final HashMap<String, HashMap<String, String>> all = new HashMap<>();
    CookieManager() {}
    public static CookieManager getInstance() { return ONLY; }
    private static String host(String url) { String out = android.net.Uri.parse(url.contains("://") ? url : "http://" + url).getHost(); return out == null ? "" : out; }

    public synchronized void setCookie(String url, String value) {
        int is = value.indexOf('='), end = value.indexOf(';');
        if (is < 0) return;
        all.computeIfAbsent(host(url), name -> new HashMap<>()).put(value.substring(0, is).trim(), value.substring(is + 1, end < 0 ? value.length() : Math.max(is + 1, end)).trim());
    }

    public void setCookie(String url, String value, ValueCallback<Boolean> done) { setCookie(url, value); if (done != null) done.onReceiveValue(true); }

    public synchronized String getCookie(String url) {
        HashMap<String, String> own = all.get(host(url));
        if (own == null || own.isEmpty()) return null;
        StringBuilder out = new StringBuilder();
        for (java.util.Map.Entry<String, String> one : own.entrySet()) out.append(out.length() > 0 ? "; " : "").append(one.getKey()).append('=').append(one.getValue());
        return out.toString();
    }

    public synchronized boolean hasCookies() { return !all.isEmpty(); }
    public synchronized void removeAllCookie() { all.clear(); }
    public void removeSessionCookie() {}
    public void removeExpiredCookie() {}
    public void removeAllCookies(ValueCallback<Boolean> done) { removeAllCookie(); if (done != null) done.onReceiveValue(true); }
    public void removeSessionCookies(ValueCallback<Boolean> done) { if (done != null) done.onReceiveValue(false); }
    public void setAcceptCookie(boolean on) {}
    public boolean acceptCookie() { return true; }
    public void setAcceptThirdPartyCookies(WebView view, boolean on) {}
    public boolean acceptThirdPartyCookies(WebView view) { return false; }
    public void flush() {}
}
