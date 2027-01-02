// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.URLSpan;
import android.util.AttributeSet;
import android.util.Base64;
import android.view.View;
import android.widget.AbsoluteLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;

/** Shows the text, the links and the pictures of a page. It does not run scripts, and knows no style sheets. */
public class WebView extends AbsoluteLayout {
    public static final String SCHEME_TEL = "tel:", SCHEME_MAILTO = "mailto:", SCHEME_GEO = "geo:0,0?q=";

    public static class HitTestResult {
        public static final int UNKNOWN_TYPE = 0, PHONE_TYPE = 2, GEO_TYPE = 3, EMAIL_TYPE = 4, IMAGE_TYPE = 5, SRC_ANCHOR_TYPE = 7, SRC_IMAGE_ANCHOR_TYPE = 8, EDIT_TEXT_TYPE = 9;
        public int getType() { return UNKNOWN_TYPE; }
        public String getExtra() { return null; }
    }

    public interface FindListener { void onFindResultReceived(int active, int count, boolean done); }
    public interface PictureListener { void onNewPicture(WebView view, android.graphics.Picture picture); }

    public abstract static class VisualStateCallback {
        public abstract void onComplete(long request);
    }

    /** A place somebody was at. */
    private static final class Place {
        final String url, data, type, base;
        int scroll;
        Place(String url, String data, String type, String base) { this.url = url; this.data = data; this.type = type; this.base = base; }
    }

    private final ScrollView scroll;
    private final TextView page;
    private final WebSettings settings;
    private final ArrayList<Place> places = new ArrayList<>();
    private int at = -1, progress = 100, turn;
    private WebViewClient client = new WebViewClient();
    private WebChromeClient chrome = new WebChromeClient();
    private String title;
    private boolean gone;
    private final Handler handler = new Handler(Looper.getMainLooper());

    public WebView(Context context) { this(context, null); }
    public WebView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.webViewStyle); }
    public WebView(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public WebView(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        page = new TextView(context);
        int side = Math.round(12 * getResources().getDisplayMetrics().density);
        page.setPadding(side, side, side, side);
        page.setTextColor(0xff1b2226);
        page.setLineSpacing(0, 1.15f);
        page.setLinkTextColor(0xff1f6f7a);
        page.setMovementMethod(LinkMovementMethod.getInstance());
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
        addView(scroll, new LayoutParams(-1, -1, 0, 0));
        settings = new WebSettings(this);
        setBackgroundColor(Color.WHITE);
        resize();
    }

    /** The app has asked for letters of another size. */
    void resize() { if (settings != null) page.setTextSize(settings.getDefaultFontSize() * settings.getTextZoom() / 100f); }

    public void setBackgroundColor(int color) {
        super.setBackgroundColor(color);
        if (page == null) return;
        boolean dark = Color.alpha(color) > 128 && Color.red(color) * 3 + Color.green(color) * 6 + Color.blue(color) < 1200;
        page.setTextColor(dark ? 0xffe8ecee : 0xff1b2226);
    }

    protected void onMeasure(int width, int height) {
        scroll.measure(width, height);
        setMeasuredDimension(resolveSize(scroll.getMeasuredWidth(), width), resolveSize(scroll.getMeasuredHeight(), height));
        scroll.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) { scroll.layout(0, 0, r - l, b - t); }

    public WebSettings getSettings() { return settings; }
    public void setWebViewClient(WebViewClient one) { client = one == null ? new WebViewClient() : one; }
    public WebViewClient getWebViewClient() { return client; }
    public void setWebChromeClient(WebChromeClient one) { chrome = one == null ? new WebChromeClient() : one; }
    public WebChromeClient getWebChromeClient() { return chrome; }

    public void loadUrl(String url) { loadUrl(url, Collections.emptyMap()); }

    public void loadUrl(String url, Map<String, String> headers) {
        if (URLUtil.isJavaScriptUrl(url)) return;
        go(new Place(url, null, null, url));
    }

    public void loadData(String data, String type, String encoding) {
        String text = data;
        if ("base64".equalsIgnoreCase(encoding)) text = new String(Base64.decode(data, Base64.DEFAULT), java.nio.charset.StandardCharsets.UTF_8);
        else if (data != null && data.indexOf('%') >= 0) text = Uri.decode(data);
        go(new Place("data:text/html", text, type, "about:blank"));
    }

    public void loadDataWithBaseURL(String base, String data, String type, String encoding, String history) {
        go(new Place(history == null ? "about:blank" : history, data == null ? "" : data, type, base == null ? "about:blank" : base));
    }

    public void postUrl(String url, byte[] data) { loadUrl(url); }

    private void go(Place place) {
        if (at >= 0) places.get(at).scroll = scroll.getScrollY();
        while (places.size() > at + 1) places.remove(places.size() - 1);
        places.add(place);
        at++;
        load(place);
    }

    private void load(Place place) {
        int mine = ++turn;
        progress = 10;
        client.onPageStarted(this, place.url, null);
        chrome.onProgressChanged(this, progress);
        WebResourceResponse own = client.shouldInterceptRequest(this, request(place.url));
        if (place.data != null) {
            handler.post(() -> { if (mine == turn) show(place, place.data, place.type); });
            return;
        }
        new Thread(() -> {
            try {
                String[] got = own != null && own.getData() != null ? new String[] {text(own.getData()), own.getMimeType()} : read(place.url);
                handler.post(() -> { if (mine == turn && !gone) show(place, got[0], got[1]); });
            } catch (IOException e) {
                handler.post(() -> { if (mine == turn && !gone) fail(place, e); });
            }
        }).start();
    }

    private static WebResourceRequest request(String url) {
        Uri uri = Uri.parse(url);
        return new WebResourceRequest() {
            public Uri getUrl() { return uri; }
            public boolean isForMainFrame() { return true; }
            public boolean isRedirect() { return false; }
            public boolean hasGesture() { return false; }
            public String getMethod() { return "GET"; }
            public Map<String, String> getRequestHeaders() { return Collections.emptyMap(); }
        };
    }

    private InputStream open(String url) throws IOException {
        if (URLUtil.isAssetUrl(url)) return getContext().getAssets().open(Uri.decode(url.substring(22).replaceAll("[?#].*", "")));
        if (URLUtil.isContentUrl(url)) return getContext().getContentResolver().openInputStream(Uri.parse(url));
        return new java.net.URL(url).openStream();
    }

    private static String text(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] part = new byte[16384];
        for (int n; (n = in.read(part)) >= 0 && out.size() < 4 << 20;) out.write(part, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    private String[] read(String url) throws IOException {
        if (URLUtil.isAboutUrl(url)) return new String[] {"", "text/html"};
        if (URLUtil.isDataUrl(url)) {
            int comma = url.indexOf(',');
            String head = comma < 0 ? "" : url.substring(5, comma), rest = url.substring(comma + 1);
            return new String[] {head.endsWith(";base64") ? new String(Base64.decode(rest, 0), "UTF-8") : Uri.decode(rest), head.startsWith("text/plain") ? "text/plain" : "text/html"};
        }
        String plain = url.replaceAll("[?#].*", "").toLowerCase();
        return new String[] {text(open(url)), plain.endsWith(".txt") || plain.endsWith(".md") ? "text/plain" : "text/html"};
    }

    private void fail(Place place, IOException e) {
        int code = e instanceof java.io.FileNotFoundException ? WebViewClient.ERROR_FILE_NOT_FOUND : e instanceof java.net.UnknownHostException ? WebViewClient.ERROR_HOST_LOOKUP : WebViewClient.ERROR_CONNECT;
        page.setText("This page cannot be shown.\n\n" + place.url);
        client.onReceivedError(this, request(place.url), new WebResourceError() {
            public int getErrorCode() { return code; }
            public CharSequence getDescription() { return "net::ERR_FAILED"; }
        });
        done(place);
    }

    private void done(Place place) {
        progress = 100;
        chrome.onProgressChanged(this, 100);
        client.onPageFinished(this, place.url);
    }

    private static String find(String html, String tag) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<" + tag + "[^>]*>(.*?)</" + tag + ">", java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.DOTALL).matcher(html);
        return m.find() ? m.group(1) : null;
    }

    private void show(Place place, String data, String type) {
        if (type != null && type.startsWith("text/plain")) {
            title = place.url;
            page.setText(data);
        } else {
            title = find(data, "title");
            if (title != null) title = Html.fromHtml(title).toString().trim();
            // What is not for the eyes goes out.
            String body = data.replaceAll("(?is)<(head|script|style|noscript|svg|template)\\b[^>]*>.*?</\\1>", "").replaceAll("(?s)<!--.*?-->", "");
            SpannableStringBuilder text = new SpannableStringBuilder(Html.fromHtml(body, Html.FROM_HTML_MODE_LEGACY, source -> picture(place, source), null));
            for (URLSpan link : text.getSpans(0, text.length(), URLSpan.class)) {
                int from = text.getSpanStart(link), to = text.getSpanEnd(link);
                text.removeSpan(link);
                text.setSpan(new ClickableSpan() {
                    public void onClick(View view) { follow(place, link.getURL()); }
                }, from, to, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int end = text.length();
            while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) end--;
            text.delete(end, text.length());
            page.setText(text);
        }
        if (title != null) chrome.onReceivedTitle(this, title);
        scroll.post(() -> scroll.scrollTo(0, place.scroll));
        done(place);
    }

    private android.graphics.drawable.Drawable picture(Place place, String source) {
        try {
            InputStream in;
            if (URLUtil.isDataUrl(source)) in = new java.io.ByteArrayInputStream(Base64.decode(source.substring(source.indexOf(',') + 1), 0));
            else {
                String url = resolve(place, source);
                if (URLUtil.isNetworkUrl(url)) return null;
                in = open(url);
            }
            Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            if (bitmap == null) return null;
            android.graphics.drawable.BitmapDrawable out = new android.graphics.drawable.BitmapDrawable(getResources(), bitmap);
            float most = Math.max(1, getWidth() - page.getPaddingLeft() - page.getPaddingRight()), density = getResources().getDisplayMetrics().density;
            float scale = Math.min(density, getWidth() == 0 ? density : most / bitmap.getWidth());
            out.setBounds(0, 0, Math.round(bitmap.getWidth() * scale), Math.round(bitmap.getHeight() * scale));
            return out;
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    private static String resolve(Place place, String link) {
        try {
            return java.net.URI.create(place.base).resolve(link).toString().replaceFirst("^file:/(?!/)", "file:///");
        } catch (IllegalArgumentException e) {
            return link;
        }
    }

    private void follow(Place place, String link) {
        if (link == null || link.startsWith("#") || URLUtil.isJavaScriptUrl(link)) return;
        String url = resolve(place, link);
        if (client.shouldOverrideUrlLoading(this, request(url))) return;
        if (URLUtil.isNetworkUrl(url) || !URLUtil.isValidUrl(url)) {
            try {
                getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (ActivityNotFoundException e) {
                loadUrl(url);
            }
            return;
        }
        loadUrl(url);
    }

    public void stopLoading() { turn++; progress = 100; }
    public void reload() { if (at >= 0) load(places.get(at)); }
    public boolean canGoBack() { return at > 0; }
    public boolean canGoForward() { return at + 1 < places.size(); }
    public boolean canGoBackOrForward(int steps) { return at + steps >= 0 && at + steps < places.size(); }
    public void goBack() { goBackOrForward(-1); }
    public void goForward() { goBackOrForward(1); }

    public void goBackOrForward(int steps) {
        if (steps == 0 || !canGoBackOrForward(steps)) return;
        places.get(at).scroll = scroll.getScrollY();
        at += steps;
        load(places.get(at));
    }

    public void clearHistory() {
        if (at < 0) return;
        Place now = places.get(at);
        places.clear();
        places.add(now);
        at = 0;
    }

    public boolean pageUp(boolean top) { return top ? scroll.fullScroll(FOCUS_UP) : scroll.pageScroll(FOCUS_UP); }
    public boolean pageDown(boolean bottom) { return bottom ? scroll.fullScroll(FOCUS_DOWN) : scroll.pageScroll(FOCUS_DOWN); }
    public String getUrl() { return at < 0 ? null : places.get(at).url; }
    public String getOriginalUrl() { return getUrl(); }
    public String getTitle() { return title; }
    public Bitmap getFavicon() { return null; }
    public int getProgress() { return progress; }
    public int getContentHeight() { return Math.round(page.getHeight() / getScale()); }
    public float getScale() { return getResources().getDisplayMetrics().density; }
    public void setInitialScale(int percent) {}
    public boolean zoomIn() { return zoomBy(10); }
    public boolean zoomOut() { return zoomBy(-10); }
    private boolean zoomBy(int more) { int now = settings.getTextZoom() + more; if (now < 30 || now > 400) return false; settings.setTextZoom(now); return true; }
    public void zoomBy(float times) { settings.setTextZoom(Math.max(30, Math.min(400, Math.round(settings.getTextZoom() * times)))); }
    public boolean canZoomIn() { return settings.getTextZoom() < 400; }
    public boolean canZoomOut() { return settings.getTextZoom() > 30; }

    /** Nobody runs scripts here, so there is no value. */
    public void evaluateJavascript(String script, ValueCallback<String> done) { if (done != null) handler.post(() -> done.onReceiveValue("null")); }
    public void addJavascriptInterface(Object one, String name) {}
    public void removeJavascriptInterface(String name) {}
    public void setDownloadListener(DownloadListener one) {}
    public void setFindListener(FindListener one) { finder = one; }
    public void setPictureListener(PictureListener one) {}
    private FindListener finder;
    private String looked = "";
    private int found;

    public int findAll(String what) {
        looked = what;
        found = -1;
        int count = 0;
        String all = page.getText().toString().toLowerCase(), small = what.toLowerCase();
        for (int i = all.indexOf(small); i >= 0 && !small.isEmpty(); i = all.indexOf(small, i + small.length())) count++;
        if (count > 0) findNext(true);
        if (finder != null) finder.onFindResultReceived(0, count, true);
        return count;
    }

    public void findAllAsync(String what) { findAll(what); }

    public void findNext(boolean forward) {
        String all = page.getText().toString().toLowerCase(), small = looked.toLowerCase();
        if (small.isEmpty() || !(page.getText() instanceof Spannable)) return;
        int next = forward ? all.indexOf(small, found + 1) : all.lastIndexOf(small, Math.max(0, found - 1));
        if (next < 0) next = forward ? all.indexOf(small) : all.lastIndexOf(small);
        if (next < 0) return;
        found = next;
        page.requestFocus();
        android.text.Selection.setSelection((Spannable) page.getText(), next, next + small.length());
        if (page.getLayout() != null) scroll.smoothScrollTo(0, Math.max(0, page.getLayout().getLineTop(page.getLayout().getLineForOffset(next)) - scroll.getHeight() / 3));
    }

    public void clearMatches() { looked = ""; if (page.getText() instanceof Spannable) android.text.Selection.removeSelection((Spannable) page.getText()); }
    /** Libraries look for more abilities behind this. There are none. */
    static Object getFactory() { return new Object(); }
    public static ClassLoader getWebViewClassLoader() { return ClassLoader.getSystemClassLoader(); }
    public static android.content.pm.PackageInfo getCurrentWebViewPackage() { return null; }
    public android.os.Looper getWebViewLooper() { return android.os.Looper.getMainLooper(); }
    public static String findAddress(String text) { return null; }
    public HitTestResult getHitTestResult() { return new HitTestResult(); }
    public void clearCache(boolean all) {}
    public void clearFormData() {}
    public void clearSslPreferences() {}
    public void clearView() { page.setText(""); }
    public void onPause() {}
    public void onResume() {}
    public void pauseTimers() {}
    public void resumeTimers() {}
    public void destroy() { gone = true; turn++; }
    public void freeMemory() {}
    public boolean isPrivateBrowsingEnabled() { return false; }
    public void setNetworkAvailable(boolean on) {}
    public void setScrollBarStyle(int style) { super.setScrollBarStyle(style); }
    public void setHorizontalScrollbarOverlay(boolean on) {}
    public void setVerticalScrollbarOverlay(boolean on) {}
    public static void setWebContentsDebuggingEnabled(boolean on) {}
    public static void setDataDirectorySuffix(String name) {}
    public static void enableSlowWholeDocumentDraw() {}
    public void setRendererPriorityPolicy(int priority, boolean waived) {}
    public void flingScroll(int x, int y) { scroll.fling(y); }
    public boolean performClick() { return super.performClick(); }
    public void setCertificate(android.net.http.SslCertificate one) {}
    public android.net.http.SslCertificate getCertificate() { return null; }

    public WebBackForwardList saveState(Bundle out) {
        if (at >= 0 && places.get(at).data == null) out.putString("page", places.get(at).url);
        return null;
    }

    public WebBackForwardList restoreState(Bundle from) {
        String url = from.getString("page");
        if (url != null) loadUrl(url);
        return null;
    }

    /** What the page shows now is on the screen after the next frame. */
    public void postVisualStateCallback(long request, VisualStateCallback then) { postOnAnimation(() -> handler.post(() -> then.onComplete(request))); }

    public WebMessagePort[] createWebMessageChannel() { return WebMessagePort.pair(); }

    /** The page gets it, but without scripts it cannot listen. */
    public void postWebMessage(WebMessage message, Uri target) { if (message.getPorts() != null) WebMessagePort.hand(message.getPorts()); }

    // Nothing compares the pages with a list of dangerous ones, and nothing is told to anybody about them.
    public static void startSafeBrowsing(Context context, ValueCallback<Boolean> done) { tell(done, false); }
    public static void setSafeBrowsingWhitelist(java.util.List<String> hosts, ValueCallback<Boolean> done) { tell(done, false); }
    public static void setSafeBrowsingAllowlist(java.util.Set<String> hosts, ValueCallback<Boolean> done) { tell(done, false); }
    public static Uri getSafeBrowsingPrivacyPolicyUrl() { return Uri.parse("about:blank"); }
    private static void tell(ValueCallback<Boolean> done, boolean value) { if (done != null) new Handler(Looper.getMainLooper()).post(() -> done.onReceiveValue(value)); }

    // Pages are shown in the app itself and not in a process of their own.
    private WebViewRenderProcessClient process;
    public WebViewRenderProcess getWebViewRenderProcess() { return null; }
    public WebViewRenderProcessClient getWebViewRenderProcessClient() { return process; }
    public void setWebViewRenderProcessClient(WebViewRenderProcessClient one) { process = one; }
    public void setWebViewRenderProcessClient(java.util.concurrent.Executor on, WebViewRenderProcessClient one) { process = one; }

    public android.print.PrintDocumentAdapter createPrintDocumentAdapter() { return createPrintDocumentAdapter("default"); }
    public android.print.PrintDocumentAdapter createPrintDocumentAdapter(String name) { return new PagePrinter(getContext(), name, page); }
}
