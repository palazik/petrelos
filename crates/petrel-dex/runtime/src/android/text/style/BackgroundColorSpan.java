// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class BackgroundColorSpan extends CharacterStyle implements UpdateAppearance, ParcelableSpan {
    private final int color;

    public BackgroundColorSpan(int color) {
        this.color = color;
    }

    public BackgroundColorSpan(Parcel in) {
        this(in.readInt());
    }

    public int getSpanTypeId() { return 12; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(color); }
    public int getBackgroundColor() { return color; }
    public void updateDrawState(TextPaint paint) { paint.bgColor = color; }
    public String toString() { return "BackgroundColorSpan{color=" + color + "}"; }
}
