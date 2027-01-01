// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;

public class ClipRectAnimation extends Animation {
    private static final int[] LOOK = {android.R.attr.left, android.R.attr.top, android.R.attr.right, android.R.attr.bottom};

    protected final Rect mFromRect = new Rect(), mToRect = new Rect();

    /** A file says it only as what goes from nothing to this. */
    public ClipRectAnimation(Context context, AttributeSet set) {
        super(context, set);
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        mToRect.set(a.getDimensionPixelSize(0, 0), a.getDimensionPixelSize(1, 0), a.getDimensionPixelSize(2, 0), a.getDimensionPixelSize(3, 0));
        a.recycle();
    }

    public ClipRectAnimation(Rect from, Rect to) {
        if (from == null || to == null) throw new RuntimeException("Expected non-null animation clip rects");
        mFromRect.set(from);
        mToRect.set(to);
    }

    public ClipRectAnimation(int fromL, int fromT, int fromR, int fromB, int toL, int toT, int toR, int toB) {
        this(new Rect(fromL, fromT, fromR, fromB), new Rect(toL, toT, toR, toB));
    }

    private static int mix(int from, int to, float t) { return from + (int) ((to - from) * t); }

    protected void applyTransformation(float t, Transformation out) {
        out.setClipRect(mix(mFromRect.left, mToRect.left, t), mix(mFromRect.top, mToRect.top, t), mix(mFromRect.right, mToRect.right, t), mix(mFromRect.bottom, mToRect.bottom, t));
    }

    public boolean willChangeTransformationMatrix() { return false; }
}
