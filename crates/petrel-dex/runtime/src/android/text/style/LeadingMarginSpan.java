// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Parcel;
import android.text.Layout;
import android.text.ParcelableSpan;

public interface LeadingMarginSpan extends ParagraphStyle {
    int getLeadingMargin(boolean first);
    void drawLeadingMargin(Canvas canvas, Paint paint, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end, boolean first, Layout layout);

    interface LeadingMarginSpan2 extends LeadingMarginSpan, WrapTogetherSpan {
        int getLeadingMarginLineCount();
    }

    class Standard implements LeadingMarginSpan, ParcelableSpan {
        private final int first, rest;

        public Standard(int first, int rest) {
            this.first = first;
            this.rest = rest;
        }

        public Standard(int every) {
            this(every, every);
        }

        public Standard(Parcel in) {
            this(in.readInt(), in.readInt());
        }

        public int getSpanTypeId() { return 10; }
        public int describeContents() { return 0; }

        public void writeToParcel(Parcel out, int flags) {
            out.writeInt(first);
            out.writeInt(rest);
        }

        public int getLeadingMargin(boolean first) { return first ? this.first : rest; }

        public void drawLeadingMargin(Canvas canvas, Paint paint, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end,
            boolean first, Layout layout) {}

        public String toString() { return "LeadingMarginSpan.Standard{first=" + first + ", rest=" + rest + "}"; }
    }
}
