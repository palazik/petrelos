// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Parcel;
import android.text.Layout;
import android.text.ParcelableSpan;

public class QuoteSpan implements LeadingMarginSpan, ParcelableSpan {
    public static final int STANDARD_STRIPE_WIDTH_PX = 2, STANDARD_GAP_WIDTH_PX = 2, STANDARD_COLOR = 0xff0000ff;

    private final int color, stripe, gap;

    public QuoteSpan() {
        this(STANDARD_COLOR);
    }

    public QuoteSpan(int color) {
        this(color, STANDARD_STRIPE_WIDTH_PX, STANDARD_GAP_WIDTH_PX);
    }

    public QuoteSpan(int color, int stripeWidth, int gapWidth) {
        this.color = color;
        stripe = stripeWidth;
        gap = gapWidth;
    }

    public QuoteSpan(Parcel in) {
        this(in.readInt(), in.readInt(), in.readInt());
    }

    public int getSpanTypeId() { return 9; }
    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeInt(color);
        out.writeInt(stripe);
        out.writeInt(gap);
    }

    public int getColor() { return color; }
    public int getStripeWidth() { return stripe; }
    public int getGapWidth() { return gap; }
    public int getLeadingMargin(boolean first) { return stripe + gap; }

    public void drawLeadingMargin(Canvas canvas, Paint paint, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end,
            boolean first, Layout layout) {
        Paint.Style style = paint.getStyle();
        int old = paint.getColor();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawRect(Math.min(x, x + dir * stripe), top, Math.max(x, x + dir * stripe), bottom, paint);
        paint.setStyle(style);
        paint.setColor(old);
    }

    public String toString() { return "QuoteSpan{color=" + String.format("#%08X", color) + ", stripeWidth=" + stripe + ", gapWidth=" + gap + "}"; }
}
