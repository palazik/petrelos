// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class SuggestionRangeSpan extends CharacterStyle implements ParcelableSpan {
    private int color;

    public SuggestionRangeSpan() {}

    public SuggestionRangeSpan(Parcel in) {
        color = in.readInt();
    }

    public int getSpanTypeId() { return 21; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(color); }
    public void setBackgroundColor(int color) { this.color = color; }
    public int getBackgroundColor() { return color; }
    public void updateDrawState(TextPaint paint) { paint.bgColor = color; }
}
