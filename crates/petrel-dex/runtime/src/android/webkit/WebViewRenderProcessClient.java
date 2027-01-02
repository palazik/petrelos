// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public abstract class WebViewRenderProcessClient {
    public abstract void onRenderProcessUnresponsive(WebView view, WebViewRenderProcess process);
    public abstract void onRenderProcessResponsive(WebView view, WebViewRenderProcess process);
}
