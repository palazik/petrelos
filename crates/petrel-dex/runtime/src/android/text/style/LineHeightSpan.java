// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Paint;
import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public interface LineHeightSpan extends ParagraphStyle, WrapTogetherSpan {
    void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm);

    interface WithDensity extends LineHeightSpan {
        void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm, TextPaint paint);
    }

    class Standard implements LineHeightSpan, ParcelableSpan {
        private final int height;

        public Standard(int height) {
            if (height <= 0) throw new IllegalArgumentException("Height:" + height + "must be positive");
            this.height = height;
        }

        public Standard(Parcel in) {
            this(in.readInt());
        }

        public int getSpanTypeId() { return 28; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeInt(height); }
        public int getHeight() { return height; }

        public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm) {
            int old = fm.descent - fm.ascent;
            if (old <= 0) return;
            fm.descent = Math.round(fm.descent * (height * 1f / old));
            fm.ascent = fm.descent - height;
        }

        public String toString() { return "LineHeightSpan.Standard{height=" + height + "}"; }
    }
}
