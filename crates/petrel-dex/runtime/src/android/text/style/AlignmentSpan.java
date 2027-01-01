// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.Layout;
import android.text.ParcelableSpan;

public interface AlignmentSpan extends ParagraphStyle {
    Layout.Alignment getAlignment();

    class Standard implements AlignmentSpan, ParcelableSpan {
        private final Layout.Alignment align;

        public Standard(Layout.Alignment align) {
            this.align = align;
        }

        public Standard(Parcel in) {
            this(Layout.Alignment.valueOf(in.readString()));
        }

        public int getSpanTypeId() { return 1; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeString(align.name()); }
        public Layout.Alignment getAlignment() { return align; }
        public String toString() { return "AlignmentSpan.Standard{alignment=" + align + "}"; }
    }
}
