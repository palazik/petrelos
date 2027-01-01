// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.TypedValue;

public class ScaleAnimation extends Animation {
    private static final int[] LOOK = {android.R.attr.fromXScale, android.R.attr.toXScale, android.R.attr.fromYScale, android.R.attr.toYScale,
        android.R.attr.pivotX, android.R.attr.pivotY};

    private final float fromX, toX, fromY, toY, pivotXValue, pivotYValue;
    private final int pivotXType, pivotYType;
    /** For each value from a file that is a size in pixels or a part of something: its type, or -1. */
    private int[] types;
    private float[] now;
    private float pivotX, pivotY;

    public ScaleAnimation(Context context, AttributeSet set) {
        super(context, set);
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        float[] v = {1, 1, 1, 1};
        types = new int[] {-1, -1, -1, -1};
        for (int i = 0; i < 4; i++) {
            TypedValue value = a.peekValue(i);
            if (value == null) continue;
            Description d = Description.parseValue(value, context);
            v[i] = d.value;
            if (value.type == TypedValue.TYPE_DIMENSION || value.type == TypedValue.TYPE_FRACTION && d.type == RELATIVE_TO_PARENT) types[i] = d.type;
        }
        Description x = Description.parseValue(a.peekValue(4), context), y = Description.parseValue(a.peekValue(5), context);
        a.recycle();
        fromX = v[0];
        toX = v[1];
        fromY = v[2];
        toY = v[3];
        pivotXType = x.type;
        pivotXValue = x.value;
        pivotYType = y.type;
        pivotYValue = y.value;
    }

    public ScaleAnimation(float fromX, float toX, float fromY, float toY) {
        this(fromX, toX, fromY, toY, 0, 0);
    }

    public ScaleAnimation(float fromX, float toX, float fromY, float toY, float pivotX, float pivotY) {
        this(fromX, toX, fromY, toY, ABSOLUTE, pivotX, ABSOLUTE, pivotY);
    }

    public ScaleAnimation(float fromX, float toX, float fromY, float toY, int pivotXType, float pivotX, int pivotYType, float pivotY) {
        this.fromX = fromX;
        this.toX = toX;
        this.fromY = fromY;
        this.toY = toY;
        this.pivotXType = pivotXType;
        pivotXValue = pivotX;
        this.pivotYType = pivotYType;
        pivotYValue = pivotY;
        now = new float[] {fromX, toX, fromY, toY};
    }

    protected void applyTransformation(float time, Transformation out) {
        float x = now[0] + (now[1] - now[0]) * time, y = now[2] + (now[3] - now[2]) * time, scale = getScaleFactor();
        out.getMatrix().setScale(x, y, scale * pivotX, scale * pivotY);
    }

    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        if (types != null) {
            now = new float[] {fromX, toX, fromY, toY};
            for (int i = 0; i < 4; i++) {
                int size = i < 2 ? width : height, parent = i < 2 ? parentWidth : parentHeight;
                if (types[i] >= 0) now[i] = size == 0 ? 1 : resolveSize(types[i], now[i], size, parent) / size;
            }
        }
        pivotX = resolveSize(pivotXType, pivotXValue, width, parentWidth);
        pivotY = resolveSize(pivotYType, pivotYValue, height, parentHeight);
    }
}
