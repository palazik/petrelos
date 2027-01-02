// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

/** A process that shows pages for an app. Pages are shown in the app itself here, so nobody gets one. */
public abstract class WebViewRenderProcess {
    public abstract boolean terminate();
}
