// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.util.ArrayList;

public class SurfaceView extends View {
    private final ArrayList<SurfaceHolder.Callback> callbacks = new ArrayList<>(1);
    private final Surface surface = new Surface();
    private int width, height, fixedWidth = -1, fixedHeight = -1, format = PixelFormat.RGB_565;
    private boolean made, creating, seen;
    private final Runnable check = this::update;

    private final SurfaceHolder holder = new SurfaceHolder() {
        public void addCallback(Callback one) { synchronized (callbacks) { if (!callbacks.contains(one)) callbacks.add(one); } }
        public void removeCallback(Callback one) { synchronized (callbacks) { callbacks.remove(one); } }
        public boolean isCreating() { return creating; }
        public void setType(int type) {}
        public void setFixedSize(int width, int height) { fixedWidth = width; fixedHeight = height; requestLayout(); post(check); }
        public void setSizeFromLayout() { setFixedSize(-1, -1); }
        public void setFormat(int format) { SurfaceView.this.format = format == PixelFormat.OPAQUE ? PixelFormat.RGB_565 : format; }
        public void setKeepScreenOn(boolean on) { SurfaceView.this.setKeepScreenOn(on); }
        public Canvas lockCanvas() { return lockCanvas(null); }
        public Canvas lockCanvas(Rect dirty) { return surface.isValid() ? surface.lockCanvas(dirty) : null; }
        public void unlockCanvasAndPost(Canvas canvas) { surface.unlockCanvasAndPost(canvas); }
        public Rect getSurfaceFrame() { return new Rect(0, 0, width, height); }
        public Surface getSurface() { return surface; }
    };

    public SurfaceView(Context context) { this(context, null, 0, 0); }
    public SurfaceView(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public SurfaceView(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public SurfaceView(Context context, AttributeSet attrs, int style, int otherwise) { super(context, attrs, style, otherwise); }

    public SurfaceHolder getHolder() { return holder; }
    public void setZOrderOnTop(boolean on) {}
    public void setZOrderMediaOverlay(boolean on) {}
    public void setSecure(boolean on) {}
    protected boolean petrelKeeps() { return false; }

    protected void onMeasure(int width, int height) {
        setMeasuredDimension(fixedWidth >= 0 ? resolveSizeAndState(fixedWidth, width, 0) : getDefaultSize(0, width),
            fixedHeight >= 0 ? resolveSizeAndState(fixedHeight, height, 0) : getDefaultSize(0, height));
    }

    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(check);
    }

    protected void onDetachedFromWindow() {
        seen = false;
        update();
        super.onDetachedFromWindow();
    }

    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        seen = visibility == VISIBLE;
        update();
    }

    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        update();
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) { if (changed) update(); }

    private void update() {
        boolean want = seen && isAttachedToWindow() && getVisibility() == VISIBLE && getWidth() > 0 && getHeight() > 0;
        int w = fixedWidth >= 0 ? fixedWidth : getWidth(), h = fixedHeight >= 0 ? fixedHeight : getHeight();
        SurfaceHolder.Callback[] all;
        synchronized (callbacks) { all = callbacks.toArray(new SurfaceHolder.Callback[0]); }
        if (!want) {
            if (!made) return;
            made = false;
            for (SurfaceHolder.Callback one : all) one.surfaceDestroyed(holder);
            surface.petrelSet(null, 0, 0);
            return;
        }
        boolean first = !made;
        if (!first && w == width && h == height) return;
        width = w;
        height = h;
        made = true;
        surface.petrelSet(this, w, h);
        if (first) {
            creating = true;
            for (SurfaceHolder.Callback one : all) one.surfaceCreated(holder);
        }
        for (SurfaceHolder.Callback one : all) one.surfaceChanged(holder, format, w, h);
        creating = false;
        for (SurfaceHolder.Callback one : all) if (one instanceof SurfaceHolder.Callback2) ((SurfaceHolder.Callback2) one).surfaceRedrawNeeded(holder);
    }

    public void draw(Canvas canvas) {
        surface.petrelDraw(canvas);
        super.draw(canvas);
    }
}
