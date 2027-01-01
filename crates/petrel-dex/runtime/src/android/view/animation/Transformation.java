// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.graphics.Insets;
import android.graphics.Matrix;
import android.graphics.Rect;

/** How a view is shown while an animation goes. */
public class Transformation {
    public static final int TYPE_IDENTITY = 0, TYPE_ALPHA = 1, TYPE_MATRIX = 2, TYPE_BOTH = 3;

    protected Matrix mMatrix;
    protected float mAlpha;
    protected int mTransformationType;
    private final Rect clip = new Rect();
    private boolean clipped;
    private Insets insets = Insets.NONE;

    public Transformation() {
        clear();
    }

    public void clear() {
        if (mMatrix == null) mMatrix = new Matrix();
        else mMatrix.reset();
        clip.setEmpty();
        clipped = false;
        mAlpha = 1;
        mTransformationType = TYPE_BOTH;
        insets = Insets.NONE;
    }

    public int getTransformationType() { return mTransformationType; }
    public void setTransformationType(int type) { mTransformationType = type; }

    public void set(Transformation other) {
        mAlpha = other.mAlpha;
        mMatrix.set(other.mMatrix);
        clip.set(other.clip);
        clipped = other.clipped;
        insets = other.insets;
        mTransformationType = other.mTransformationType;
    }

    private void rest(Transformation other) {
        mAlpha *= other.mAlpha;
        if (other.clipped) {
            if (clipped) clip.set(clip.left + other.clip.left, clip.top + other.clip.top, clip.right + other.clip.right, clip.bottom + other.clip.bottom);
            else setClipRect(other.clip);
        }
        insets = Insets.add(insets, other.insets);
    }

    /** The other one happens first. */
    public void compose(Transformation other) {
        mMatrix.preConcat(other.mMatrix);
        rest(other);
    }

    public void postCompose(Transformation other) {
        mMatrix.postConcat(other.mMatrix);
        rest(other);
    }

    public Matrix getMatrix() { return mMatrix; }
    public void setAlpha(float alpha) { mAlpha = alpha; }
    public float getAlpha() { return mAlpha; }
    public void setClipRect(Rect box) { setClipRect(box.left, box.top, box.right, box.bottom); }

    public void setClipRect(int left, int top, int right, int bottom) {
        clip.set(left, top, right, bottom);
        clipped = true;
    }

    public Rect getClipRect() { return clip; }
    public boolean hasClipRect() { return clipped; }
    public void setInsets(Insets insets) { this.insets = insets; }
    public void setInsets(int left, int top, int right, int bottom) { insets = Insets.of(left, top, right, bottom); }
    public Insets getInsets() { return insets; }
    public String toString() { return "Transformation" + toShortString(); }
    public String toShortString() { return "{alpha=" + mAlpha + " matrix=" + mMatrix + "}"; }
}
