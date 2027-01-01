// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Parcel;
import android.text.ParcelableSpan;

public interface LineBackgroundSpan extends ParagraphStyle {
    void drawBackground(Canvas canvas, Paint paint, int left, int right, int top, int baseline, int bottom, CharSequence text, int start, int end, int lineNumber);

    class Standard implements LineBackgroundSpan, ParcelableSpan {
        private final int color;

        public Standard(int color) {
            this.color = color;
        }

        public Standard(Parcel in) {
            this(in.readInt());
        }

        public int getSpanTypeId() { return 27; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeInt(color); }
        public final int getColor() { return color; }

        public void drawBackground(Canvas canvas, Paint paint, int left, int right, int top, int baseline, int bottom, CharSequence text, int start, int end, int line) {
            int old = paint.getColor();
            paint.setColor(color);
            canvas.drawRect(left, top, right, bottom, paint);
            paint.setColor(old);
        }

        public String toString() { return "LineBackgroundSpan.Standard{color=" + String.format("#%08X", color) + "}"; }
    }
}
