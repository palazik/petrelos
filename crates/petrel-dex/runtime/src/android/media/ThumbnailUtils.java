// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.graphics.Bitmap;

public class ThumbnailUtils {
    public static final int OPTIONS_RECYCLE_INPUT = 2;
    public static Bitmap extractThumbnail(Bitmap from, int width, int height) { return extractThumbnail(from, width, height, 0); }

    /** The middle of a picture, as large as it fits. */
    public static Bitmap extractThumbnail(Bitmap from, int width, int height, int options) {
        if (from == null) return null;
        float scale = Math.max((float) width / from.getWidth(), (float) height / from.getHeight());
        int w = Math.max(1, Math.min(from.getWidth(), Math.round(width / scale))), h = Math.max(1, Math.min(from.getHeight(), Math.round(height / scale)));
        Bitmap part = Bitmap.createBitmap(from, (from.getWidth() - w) / 2, (from.getHeight() - h) / 2, w, h), out = Bitmap.createScaledBitmap(part, width, height, true);
        if ((options & OPTIONS_RECYCLE_INPUT) != 0 && out != from) from.recycle();
        return out;
    }

    public static Bitmap createVideoThumbnail(String path, int kind) { return null; }
    public static Bitmap createAudioThumbnail(String path, int kind) { return null; }
}
