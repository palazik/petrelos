// SPDX-License-Identifier: GPL-3.0-or-later
package android.print;

import android.os.Parcel;
import android.os.Parcelable;

public final class PageRange implements Parcelable {
    public static final PageRange ALL_PAGES = new PageRange(0, Integer.MAX_VALUE);
    public static final Parcelable.Creator<PageRange> CREATOR = new Parcelable.Creator<PageRange>() {
        public PageRange createFromParcel(Parcel in) { return (PageRange) in.readValue(null); }
        public PageRange[] newArray(int size) { return new PageRange[size]; }
    };
    private final int start, end;

    public PageRange(int start, int end) {
        if (start < 0) throw new IllegalArgumentException("start cannot be less than zero.");
        if (end < 0) throw new IllegalArgumentException("end cannot be less than zero.");
        if (start > end) throw new IllegalArgumentException("start must be lesser than end.");
        this.start = start;
        this.end = end;
    }

    public int getStart() { return start; }
    public int getEnd() { return end; }
    public boolean equals(Object other) { return other instanceof PageRange && ((PageRange) other).start == start && ((PageRange) other).end == end; }
    public int hashCode() { return start * 31 + end; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return this.equals(ALL_PAGES) ? "PageRange[<all pages>]" : "PageRange[" + start + " - " + end + "]"; }
}
