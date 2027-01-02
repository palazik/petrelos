// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Bitmap;
import petrel.Draw;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Parcel;
import android.os.Parcelable;

/** Something that can be drawn on at any time and by any thread. */
public class Surface implements Parcelable {
    public static final int ROTATION_0 = 0, ROTATION_90 = 1, ROTATION_180 = 2, ROTATION_270 = 3;
    public static final Creator<Surface> CREATOR = new Creator<Surface>() {
        public Surface createFromParcel(Parcel in) { return new Surface(); }
        public Surface[] newArray(int size) { return new Surface[size]; }
    };

    public static class OutOfResourcesException extends RuntimeException {
        public OutOfResourcesException() {}
        public OutOfResourcesException(String text) { super(text); }
    }

    private View view;
    private int width, height;
    private Canvas open, shown;

    public Surface() {}
    public Surface(android.graphics.SurfaceTexture texture) {}

    synchronized void petrelSet(View view, int width, int height) {
        this.view = view;
        this.width = width;
        this.height = height;
        if (view == null) shown = null;
    }

    public synchronized boolean isValid() { return view != null; }
    public void release() { petrelSet(null, 0, 0); }

    public synchronized Canvas lockCanvas(Rect dirty) {
        if (view == null) throw new IllegalArgumentException("the surface is not valid");
        if (open != null) throw new IllegalStateException("Surface was already locked");
        open = new Canvas();
        open.petrelStart(width, height);
        if (dirty != null) {
            dirty.set(0, 0, width, height);
            // What was there stays, as far as it is not drawn over.
            if (shown != null && Draw.levels(shown.petrel) > 24) {
                // Each frame is drawn on all before it. That becomes one picture now and then.
                Bitmap flat = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                shown.petrelPlay(new Canvas(flat));
                open.petrelDraw(flat, 0, 0, width, height, 0, 0, width, height, null);
            } else if (shown != null) {
                shown.petrelPlay(open);
            }
        }
        return open;
    }

    public Canvas lockHardwareCanvas() { return lockCanvas(null); }

    public void unlockCanvasAndPost(Canvas canvas) {
        synchronized (this) {
            if (canvas != open) throw new IllegalArgumentException("canvas object must be the same instance that was previously returned by lockCanvas");
            shown = open;
            open = null;
            if (view == null) return;
        }
        view.postInvalidate();
    }

    public void unlockCanvas(Canvas canvas) { unlockCanvasAndPost(canvas); }

    synchronized void petrelDraw(Canvas canvas) { if (shown != null) shown.petrelPlay(canvas); }
    public void setFrameRate(float rate, int how) {}
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
    synchronized int[] petrelSize() { return new int[] {width, height}; }
}
