// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public class WebChromeClient {
    public interface CustomViewCallback { void onCustomViewHidden(); }

    public abstract static class FileChooserParams {
        public static final int MODE_OPEN = 0, MODE_OPEN_MULTIPLE = 1, MODE_OPEN_FOLDER = 2, MODE_SAVE = 3, PERMISSION_MODE_READ = 0, PERMISSION_MODE_READ_WRITE = 1;
        public abstract int getMode();
        public abstract String[] getAcceptTypes();
        public abstract boolean isCaptureEnabled();
        public abstract CharSequence getTitle();
        public abstract String getFilenameHint();
        public int getPermissionMode() { return PERMISSION_MODE_READ; }
        public abstract android.content.Intent createIntent();

        /** The files that somebody has chosen, or null if nobody has. */
        public static android.net.Uri[] parseResult(int result, android.content.Intent data) {
            if (data == null || result != android.app.Activity.RESULT_OK) return null;
            android.content.ClipData clip = data.getClipData();
            if (clip == null || clip.getItemCount() == 0) return data.getData() == null ? null : new android.net.Uri[] {data.getData()};
            android.net.Uri[] out = new android.net.Uri[clip.getItemCount()];
            for (int i = 0; i < out.length; i++) out[i] = clip.getItemAt(i).getUri();
            return out;
        }
    }

    public WebChromeClient() {}
    public void onProgressChanged(android.webkit.WebView a, int b) {}
    public void onReceivedTitle(android.webkit.WebView a, String b) {}
    public void onReceivedIcon(android.webkit.WebView a, android.graphics.Bitmap b) {}
    public void onReceivedTouchIconUrl(android.webkit.WebView a, String b, boolean c) {}
    public void onShowCustomView(android.view.View a, android.webkit.WebChromeClient.CustomViewCallback b) {}
    public void onShowCustomView(android.view.View a, int b, android.webkit.WebChromeClient.CustomViewCallback c) {}
    public void onHideCustomView() {}
    public boolean onCreateWindow(android.webkit.WebView a, boolean b, boolean c, android.os.Message d) { return false; }
    public void onRequestFocus(android.webkit.WebView a) {}
    public void onCloseWindow(android.webkit.WebView a) {}
    public boolean onJsAlert(android.webkit.WebView a, String b, String c, android.webkit.JsResult d) { return false; }
    public boolean onJsConfirm(android.webkit.WebView a, String b, String c, android.webkit.JsResult d) { return false; }
    public boolean onJsPrompt(android.webkit.WebView a, String b, String c, String d, android.webkit.JsPromptResult e) { return false; }
    public boolean onJsBeforeUnload(android.webkit.WebView a, String b, String c, android.webkit.JsResult d) { return false; }
    public void onExceededDatabaseQuota(String a, String b, long c, long d, long e, android.webkit.WebStorage.QuotaUpdater f) {}
    public void onReachedMaxAppCacheSize(long a, long b, android.webkit.WebStorage.QuotaUpdater c) {}
    public void onGeolocationPermissionsShowPrompt(String a, android.webkit.GeolocationPermissions.Callback b) {}
    public void onGeolocationPermissionsHidePrompt() {}
    public void onPermissionRequest(android.webkit.PermissionRequest a) {}
    public void onPermissionRequestCanceled(android.webkit.PermissionRequest a) {}
    public boolean onJsTimeout() { return false; }
    public void onConsoleMessage(String a, int b, String c) {}
    public boolean onConsoleMessage(android.webkit.ConsoleMessage a) { return false; }
    public android.graphics.Bitmap getDefaultVideoPoster() { return null; }
    public android.view.View getVideoLoadingProgressView() { return null; }
    public void getVisitedHistory(android.webkit.ValueCallback<String[]> a) {}
    public boolean onShowFileChooser(android.webkit.WebView a, android.webkit.ValueCallback<android.net.Uri[]> b, android.webkit.WebChromeClient.FileChooserParams c) { return false; }
    public void openFileChooser(android.webkit.ValueCallback<android.net.Uri> a, String b, String c) {}
}
