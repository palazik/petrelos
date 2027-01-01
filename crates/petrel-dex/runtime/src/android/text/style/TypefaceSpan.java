// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Typeface;
import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class TypefaceSpan extends MetricAffectingSpan implements ParcelableSpan {
    private final String family;
    private final Typeface typeface;

    public TypefaceSpan(String family) {
        this.family = family;
        typeface = null;
    }

    public TypefaceSpan(Typeface typeface) {
        family = null;
        this.typeface = typeface;
    }

    public TypefaceSpan(Parcel in) {
        this(in.readString());
    }

    public int getSpanTypeId() { return 13; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeString(family); }
    public String getFamily() { return family; }
    public Typeface getTypeface() { return typeface; }
    public void updateMeasureState(TextPaint paint) { updateDrawState(paint); }
    public String toString() { return "TypefaceSpan{family='" + family + "', typeface=" + typeface + "}"; }

    public void updateDrawState(TextPaint paint) {
        Typeface old = paint.getTypeface();
        int style = old == null ? 0 : old.getStyle();
        if (typeface != null) paint.setTypeface(style == 0 ? typeface : Typeface.create(typeface, typeface.getStyle() | style));
        else if (family != null) paint.setTypeface(Typeface.create(family, style));
    }
}
