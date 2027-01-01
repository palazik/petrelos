// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.util.AttributeSet;

public class TextureView extends View {
    public interface SurfaceTextureListener {
        void onSurfaceTextureAvailable(SurfaceTexture texture, int width, int height);
        void onSurfaceTextureSizeChanged(SurfaceTexture texture, int width, int height);
        boolean onSurfaceTextureDestroyed(SurfaceTexture texture);
        void onSurfaceTextureUpdated(SurfaceTexture texture);
    }

    private final Surface surface = new Surface();
    private final SurfaceTexture texture = new SurfaceTexture(0);
    private SurfaceTextureListener listener;
    private boolean made;

    public TextureView(Context context) { super(context); }
    public TextureView(Context context, AttributeSet attrs) { super(context, attrs); }
    public TextureView(Context context, AttributeSet attrs, int style) { super(context, attrs, style); }
    public TextureView(Context context, AttributeSet attrs, int style, int otherwise) { super(context, attrs, style, otherwise); }
    public SurfaceTextureListener getSurfaceTextureListener() { return listener; }
    public void setSurfaceTextureListener(SurfaceTextureListener one) { listener = one; }
    public SurfaceTexture getSurfaceTexture() { return made ? texture : null; }
    public boolean isAvailable() { return made; }
    public void setOpaque(boolean on) {}
    public Matrix getTransform(Matrix out) { return out == null ? new Matrix() : out; }
    public void setTransform(Matrix matrix) {}
    public Bitmap getBitmap() { return null; }
    public Canvas lockCanvas() { return lockCanvas(null); }
    public Canvas lockCanvas(Rect dirty) { return made ? surface.lockCanvas(dirty) : null; }
    public void unlockCanvasAndPost(Canvas canvas) { surface.unlockCanvasAndPost(canvas); }

    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        surface.petrelSet(this, width, height);
        boolean first = !made;
        made = true;
        if (listener == null) return;
        if (first) listener.onSurfaceTextureAvailable(texture, width, height);
        else listener.onSurfaceTextureSizeChanged(texture, width, height);
    }

    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (made && listener != null) listener.onSurfaceTextureDestroyed(texture);
        made = false;
        surface.petrelSet(null, 0, 0);
    }

    protected void onDraw(Canvas canvas) { surface.petrelDraw(canvas); }
}
