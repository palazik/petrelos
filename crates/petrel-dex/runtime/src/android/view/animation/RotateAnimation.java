// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

public class RotateAnimation extends Animation {
    private static final int[] LOOK = {android.R.attr.fromDegrees, android.R.attr.toDegrees, android.R.attr.pivotX, android.R.attr.pivotY};

    private final float from, to, pivotXValue, pivotYValue;
    private final int pivotXType, pivotYType;
    private float pivotX, pivotY;

    public RotateAnimation(Context context, AttributeSet set) {
        super(context, set);
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        from = a.getFloat(0, 0);
        to = a.getFloat(1, 0);
        Description x = Description.parseValue(a.peekValue(2), context), y = Description.parseValue(a.peekValue(3), context);
        a.recycle();
        pivotXType = x.type;
        pivotXValue = x.value;
        pivotYType = y.type;
        pivotYValue = y.value;
    }

    public RotateAnimation(float from, float to) {
        this(from, to, 0, 0);
    }

    public RotateAnimation(float from, float to, float pivotX, float pivotY) {
        this(from, to, ABSOLUTE, pivotX, ABSOLUTE, pivotY);
    }

    public RotateAnimation(float from, float to, int pivotXType, float pivotX, int pivotYType, float pivotY) {
        this.from = from;
        this.to = to;
        this.pivotXType = pivotXType;
        pivotXValue = pivotX;
        this.pivotYType = pivotYType;
        pivotYValue = pivotY;
    }

    protected void applyTransformation(float time, Transformation out) {
        float scale = getScaleFactor();
        out.getMatrix().setRotate(from + (to - from) * time, pivotX * scale, pivotY * scale);
    }

    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        pivotX = resolveSize(pivotXType, pivotXValue, width, parentWidth);
        pivotY = resolveSize(pivotYType, pivotYValue, height, parentHeight);
    }
}
