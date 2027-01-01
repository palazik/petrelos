// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Parcel;
import android.text.Layout;
import android.text.ParcelableSpan;
import android.text.Spanned;

public class BulletSpan implements LeadingMarginSpan, ParcelableSpan {
    public static final int STANDARD_GAP_WIDTH = 2;

    private final int gap, color, radius;
    private final boolean colored;

    public BulletSpan() {
        this(STANDARD_GAP_WIDTH, 0, false, 4);
    }

    public BulletSpan(int gapWidth) {
        this(gapWidth, 0, false, 4);
    }

    public BulletSpan(int gapWidth, int color) {
        this(gapWidth, color, true, 4);
    }

    public BulletSpan(int gapWidth, int color, int bulletRadius) {
        this(gapWidth, color, true, bulletRadius);
    }

    private BulletSpan(int gap, int color, boolean colored, int radius) {
        this.gap = gap;
        this.color = color;
        this.colored = colored;
        this.radius = radius;
    }

    public BulletSpan(Parcel in) {
        this(in.readInt(), in.readInt(), in.readInt() != 0, in.readInt());
    }

    public int getSpanTypeId() { return 8; }
    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeInt(gap);
        out.writeInt(color);
        out.writeInt(colored ? 1 : 0);
        out.writeInt(radius);
    }

    public int getLeadingMargin(boolean first) { return 2 * radius + gap; }
    public int getGapWidth() { return gap; }
    public int getBulletRadius() { return radius; }
    public int getColor() { return color; }

    public void drawLeadingMargin(Canvas canvas, Paint paint, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end,
            boolean first, Layout layout) {
        if (((Spanned) text).getSpanStart(this) != start) return;
        Paint.Style style = paint.getStyle();
        int old = paint.getColor();
        if (colored) paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        // At the middle of the first line, and not of the room that line spacing adds.
        if (layout != null) bottom -= layout.getLineExtra(layout.getLineForOffset(start));
        canvas.drawCircle(x + dir * radius, (top + bottom) / 2f, radius, paint);
        paint.setColor(old);
        paint.setStyle(style);
    }

    public String toString() { return "BulletSpan{gapWidth=" + gap + ", bulletRadius=" + radius + ", color=" + String.format("%08X", color) + "}"; }
}
