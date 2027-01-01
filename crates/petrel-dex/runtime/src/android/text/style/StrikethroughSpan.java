// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class StrikethroughSpan extends CharacterStyle implements UpdateAppearance, ParcelableSpan {
    public StrikethroughSpan() {}
    public StrikethroughSpan(Parcel in) {}

    public int getSpanTypeId() { return 5; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
    public void updateDrawState(TextPaint paint) { paint.setStrikeThruText(true); }
    public String toString() { return "StrikethroughSpan{}"; }
}
