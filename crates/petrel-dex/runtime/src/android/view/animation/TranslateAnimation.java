// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

public class TranslateAnimation extends Animation {
    private static final int[] LOOK = {android.R.attr.fromXDelta, android.R.attr.toXDelta, android.R.attr.fromYDelta, android.R.attr.toYDelta};

    private final int fromXType, toXType, fromYType, toYType;
    protected float mFromXValue, mToXValue, mFromYValue, mToYValue, mFromXDelta, mToXDelta, mFromYDelta, mToYDelta;

    public TranslateAnimation(Context context, AttributeSet set) {
        super(context, set);
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        Description x = Description.parseValue(a.peekValue(0), context), x2 = Description.parseValue(a.peekValue(1), context);
        Description y = Description.parseValue(a.peekValue(2), context), y2 = Description.parseValue(a.peekValue(3), context);
        a.recycle();
        fromXType = x.type;
        mFromXValue = x.value;
        toXType = x2.type;
        mToXValue = x2.value;
        fromYType = y.type;
        mFromYValue = y.value;
        toYType = y2.type;
        mToYValue = y2.value;
    }

    public TranslateAnimation(float fromX, float toX, float fromY, float toY) {
        this(ABSOLUTE, fromX, ABSOLUTE, toX, ABSOLUTE, fromY, ABSOLUTE, toY);
    }

    public TranslateAnimation(int fromXType, float fromX, int toXType, float toX, int fromYType, float fromY, int toYType, float toY) {
        this.fromXType = fromXType;
        mFromXValue = fromX;
        this.toXType = toXType;
        mToXValue = toX;
        this.fromYType = fromYType;
        mFromYValue = fromY;
        this.toYType = toYType;
        mToYValue = toY;
    }

    protected void applyTransformation(float time, Transformation out) {
        out.getMatrix().setTranslate(mFromXDelta + (mToXDelta - mFromXDelta) * time, mFromYDelta + (mToYDelta - mFromYDelta) * time);
    }

    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        mFromXDelta = resolveSize(fromXType, mFromXValue, width, parentWidth);
        mToXDelta = resolveSize(toXType, mToXValue, width, parentWidth);
        mFromYDelta = resolveSize(fromYType, mFromYValue, height, parentHeight);
        mToYDelta = resolveSize(toYType, mToYValue, height, parentHeight);
    }
}
