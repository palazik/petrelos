// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.content.Context;
import android.net.Uri;

public class MediaScannerConnection {
    public interface OnScanCompletedListener { void onScanCompleted(String path, Uri uri); }
    public interface MediaScannerConnectionClient extends OnScanCompletedListener { void onMediaScannerConnected(); }
    public MediaScannerConnection(Context context, MediaScannerConnectionClient client) {}
    public void connect() {}
    public void disconnect() {}
    public boolean isConnected() { return false; }
    public void scanFile(String path, String type) {}

    public static void scanFile(Context context, String[] paths, String[] types, OnScanCompletedListener one) {
        if (one != null) for (String path : paths) new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> one.onScanCompleted(path, null));
    }
}
