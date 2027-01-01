// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

public final class Space extends View {
    public Space(Context context) { this(context, null); }
    public Space(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public Space(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public Space(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
    }

    public void draw(Canvas canvas) {}

    private static int size(int wanted, int spec) {
        int mode = MeasureSpec.getMode(spec), size = MeasureSpec.getSize(spec);
        return mode == MeasureSpec.EXACTLY ? size : mode == MeasureSpec.AT_MOST ? Math.min(wanted, size) : wanted;
    }

    protected void onMeasure(int width, int height) { setMeasuredDimension(size(getSuggestedMinimumWidth(), width), size(getSuggestedMinimumHeight(), height)); }
}
