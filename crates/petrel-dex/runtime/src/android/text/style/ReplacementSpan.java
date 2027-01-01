// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;

public abstract class ReplacementSpan extends MetricAffectingSpan {
    private CharSequence description;

    public abstract int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm);
    public abstract void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint);
    public CharSequence getContentDescription() { return description; }
    public void setContentDescription(CharSequence text) { description = text; }
    public void updateMeasureState(TextPaint paint) {}
    public void updateDrawState(TextPaint paint) {}
}
