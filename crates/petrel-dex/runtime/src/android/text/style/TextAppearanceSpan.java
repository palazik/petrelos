// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.os.LocaleList;
import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class TextAppearanceSpan extends MetricAffectingSpan implements ParcelableSpan {
    private static final int[] LOOK = {android.R.attr.textSize, android.R.attr.textStyle, android.R.attr.textColor, android.R.attr.textColorLink,
        android.R.attr.fontFamily, android.R.attr.typeface, android.R.attr.shadowColor, android.R.attr.shadowDx, android.R.attr.shadowDy,
        android.R.attr.shadowRadius, android.R.attr.letterSpacing};

    private final String family;
    private final int style, size;
    private final ColorStateList color, link;
    private Typeface typeface;
    private int shadow;
    private float shadowX, shadowY, shadowRadius, spacing;
    private boolean spaced;

    public TextAppearanceSpan(Context context, int appearance) {
        this(context, appearance, -1);
    }

    /** `colorList` is a place in the list of colours that old themes have; those of ours have none. */
    public TextAppearanceSpan(Context context, int appearance, int colorList) {
        TypedArray a = context.obtainStyledAttributes(appearance, LOOK);
        size = a.getDimensionPixelSize(0, -1);
        style = a.getInt(1, 0);
        color = a.getColorStateList(2);
        link = a.getColorStateList(3);
        String name = a.getString(4);
        if (name == null) {
            int kind = a.getInt(5, 0);
            name = kind == 1 ? "sans" : kind == 2 ? "serif" : kind == 3 ? "monospace" : null;
        }
        family = name;
        shadow = a.getColor(6, 0);
        shadowX = a.getFloat(7, 0);
        shadowY = a.getFloat(8, 0);
        shadowRadius = a.getFloat(9, 0);
        spaced = a.hasValue(10);
        spacing = a.getFloat(10, 0);
        a.recycle();
    }

    public TextAppearanceSpan(String family, int style, int size, ColorStateList color, ColorStateList linkColor) {
        this.family = family;
        this.style = style;
        this.size = size;
        this.color = color;
        link = linkColor;
    }

    public TextAppearanceSpan(Parcel in) {
        family = in.readString();
        style = in.readInt();
        size = in.readInt();
        color = in.readParcelable(null);
        link = in.readParcelable(null);
        shadow = in.readInt();
        shadowX = in.readFloat();
        shadowY = in.readFloat();
        shadowRadius = in.readFloat();
        spaced = in.readBoolean();
        spacing = in.readFloat();
    }

    public int getSpanTypeId() { return 17; }
    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeString(family);
        out.writeInt(style);
        out.writeInt(size);
        out.writeParcelable(color, flags);
        out.writeParcelable(link, flags);
        out.writeInt(shadow);
        out.writeFloat(shadowX);
        out.writeFloat(shadowY);
        out.writeFloat(shadowRadius);
        out.writeBoolean(spaced);
        out.writeFloat(spacing);
    }

    public String getFamily() { return family; }
    public ColorStateList getTextColor() { return color; }
    public ColorStateList getLinkTextColor() { return link; }
    public int getTextSize() { return size; }
    public int getTextStyle() { return style; }
    public int getTextFontWeight() { return -1; }
    public LocaleList getTextLocales() { return null; }
    public Typeface getTypeface() { return typeface; }
    public int getShadowColor() { return shadow; }
    public float getShadowDx() { return shadowX; }
    public float getShadowDy() { return shadowY; }
    public float getShadowRadius() { return shadowRadius; }
    public String getFontFeatureSettings() { return null; }
    public String getFontVariationSettings() { return null; }
    public boolean isElegantTextHeight() { return false; }
    public float getLetterSpacing() { return spacing; }

    public void updateDrawState(TextPaint paint) {
        updateMeasureState(paint);
        if (color != null) paint.setColor(color.getColorForState(paint.drawableState, 0));
        if (link != null) paint.linkColor = link.getColorForState(paint.drawableState, 0);
        if (shadow != 0) paint.setShadowLayer(shadowRadius, shadowX, shadowY, shadow);
    }

    public void updateMeasureState(TextPaint paint) {
        if (family != null || style != 0) {
            Typeface old = paint.getTypeface();
            int all = style | (old == null ? 0 : old.getStyle());
            paint.setTypeface(family != null ? Typeface.create(family, all) : Typeface.create(old == null ? Typeface.DEFAULT : old, all));
        }
        if (size > 0) paint.setTextSize(size);
        if (spaced) paint.setLetterSpacing(spacing);
    }

    public String toString() { return "TextAppearanceSpan{familyName='" + family + "', style=" + style + ", textSize=" + size + ", textColor=" + color + ", textColorLink=" + link + "}"; }
}
