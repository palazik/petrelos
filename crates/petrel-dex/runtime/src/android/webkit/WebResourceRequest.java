// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import android.net.Uri;

public interface WebResourceRequest {
    Uri getUrl();
    boolean isForMainFrame();
    boolean isRedirect();
    boolean hasGesture();
    String getMethod();
    java.util.Map<String, String> getRequestHeaders();
}
