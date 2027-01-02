// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Handler;

/** What is on a surface or in a window, as a picture. */
public final class PixelCopy {
    public static final int SUCCESS = 0, ERROR_UNKNOWN = 1, ERROR_TIMEOUT = 2, ERROR_SOURCE_NO_DATA = 3, ERROR_SOURCE_INVALID = 4, ERROR_DESTINATION_INVALID = 5;

    public interface OnPixelCopyFinishedListener {
        void onPixelCopyFinished(int result);
    }

    private interface Source {
        void draw(Canvas canvas);
    }

    private PixelCopy() {}

    public static void request(SurfaceView from, Bitmap to, OnPixelCopyFinishedListener listener, Handler handler) { request(from.getHolder().getSurface(), null, to, listener, handler); }
    public static void request(SurfaceView from, Rect part, Bitmap to, OnPixelCopyFinishedListener listener, Handler handler) { request(from.getHolder().getSurface(), part, to, listener, handler); }
    public static void request(Surface from, Bitmap to, OnPixelCopyFinishedListener listener, Handler handler) { request(from, null, to, listener, handler); }
    public static void request(Window from, Bitmap to, OnPixelCopyFinishedListener listener, Handler handler) { request(from, null, to, listener, handler); }

    public static void request(Surface from, Rect part, Bitmap to, OnPixelCopyFinishedListener listener, Handler handler) {
        if (!from.isValid()) throw new IllegalArgumentException("Surface isn't valid, source.isValid() == false");
        int[] size = from.petrelSize();
        copy(size[0], size[1], from::petrelDraw, part, to, listener, handler);
    }

    public static void request(Window from, Rect part, Bitmap to, OnPixelCopyFinishedListener listener, Handler handler) {
        View all = from.peekDecorView();
        if (all == null) throw new IllegalArgumentException("Only able to copy windows with decor views");
        if (!all.isAttachedToWindow()) throw new IllegalArgumentException("Window doesn't have a backing surface!");
        copy(all.getWidth(), all.getHeight(), all::draw, part, to, listener, handler);
    }

    private static void copy(int width, int height, Source source, Rect part, Bitmap to, OnPixelCopyFinishedListener listener, Handler handler) {
        if (to == null || to.isRecycled() || !to.isMutable()) throw new IllegalArgumentException(to == null ? "Bitmap cannot be null" : to.isRecycled() ? "Bitmap is recycled" : "Bitmap is immutable");
        if (part != null && part.isEmpty()) throw new IllegalArgumentException("sourceRect is empty");
        Rect area = new Rect(0, 0, width, height);
        int result = area.isEmpty() || part != null && !area.intersect(part) ? ERROR_SOURCE_NO_DATA : SUCCESS;
        if (result == SUCCESS) {
            to.eraseColor(0);
            Canvas canvas = new Canvas(to);
            canvas.scale((float) to.getWidth() / area.width(), (float) to.getHeight() / area.height());
            canvas.translate(-area.left, -area.top);
            source.draw(canvas);
        }
        handler.post(() -> listener.onPixelCopyFinished(result));
    }
}
