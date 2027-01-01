// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class ForegroundColorSpan extends CharacterStyle implements UpdateAppearance, ParcelableSpan {
    private final int color;

    public ForegroundColorSpan(int color) {
        this.color = color;
    }

    public ForegroundColorSpan(Parcel in) {
        this(in.readInt());
    }

    public int getSpanTypeId() { return 2; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(color); }
    public int getForegroundColor() { return color; }
    public void updateDrawState(TextPaint paint) { paint.setColor(color); }
    public String toString() { return "ForegroundColorSpan{color=" + color + "}"; }
}
