// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class UnderlineSpan extends CharacterStyle implements UpdateAppearance, ParcelableSpan {
    public UnderlineSpan() {}
    public UnderlineSpan(Parcel in) {}

    public int getSpanTypeId() { return 6; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
    public void updateDrawState(TextPaint paint) { paint.setUnderlineText(true); }
    public String toString() { return "UnderlineSpan{}"; }
}
