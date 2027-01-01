// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;

/** Small questions that the widgets ask about their looks. */
public final class Looks {
    private Looks() {}

    /** Whether the XML itself names an attribute, even if only to say that there is none (`@null`). */
    public static boolean said(AttributeSet attrs, int attribute) {
        if (attrs == null) return false;
        for (int i = attrs.getAttributeCount() - 1; i >= 0; i--) {
            if (attrs.getAttributeNameResource(i) == attribute) return true;
        }
        return false;
    }

    /** Whether a widget has the looks of Android's own style of this kind, or of a style that builds on it. */
    public static boolean ours(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes, int kind) {
        if (defStyleAttr == kind) return true;
        TypedArray a = context.obtainStyledAttributes(attrs, new int[] {kind}, defStyleAttr, defStyleRes);
        // In a theme this attribute is the name of a style; only a style of Android's says yes.
        boolean yes = a.getType(0) == android.util.TypedValue.TYPE_INT_BOOLEAN;
        a.recycle();
        return yes;
    }

    /** One of our own pictures: a sign of the widgets, or what `Pictures` has. */
    public static Drawable picture(Context context, String name) {
        int ink = 0;
        switch (name) {
            case "more": case "close": case "back": case "search": case "go": case "down":
                ink = color(context, android.R.attr.textColorPrimary, Host.dark() ? 0xffe8eaee : 0xff1d2024);
                break;
            default:
        }
        switch (name) {
            case "more": return new Glyph(Glyph.MORE, 24, ink);
            case "close": return new Glyph(Glyph.CLOSE, 24, ink);
            case "back": return new Glyph(Glyph.ARROW, 24, ink);
            case "search": return new Glyph(Glyph.SEARCH, 24, ink);
            case "go": return new Glyph(Glyph.GO, 24, ink);
            case "down": return new Glyph(Glyph.DOWN, 24, ink);
            case "popup": {
                GradientDrawable panel = new GradientDrawable();
                panel.setColor(color(context, android.R.attr.colorBackgroundFloating, Host.dark() ? 0xff24272c : 0xffffffff));
                panel.setCornerRadius(dp(16));
                panel.setPadding(0, dp(6), 0, dp(6));
                panel.setStroke(Math.max(1, dp(0.5f)), faint(color(context, android.R.attr.textColorSecondary, 0xff808080), 0.25f));
                return panel;
            }
            default:
        }
        return Pictures.make(name, context.getResources(), context.getTheme());
    }

    /** A colour of the theme. */
    public static int color(Context context, int attribute, int otherwise) {
        TypedArray a = context.obtainStyledAttributes(new int[] {attribute});
        int color = otherwise;
        try {
            ColorStateList list = a.hasValue(0) ? a.getColorStateList(0) : null;
            if (list != null) color = list.getDefaultColor();
        } catch (RuntimeException e) {
            // Something that is no colour.
        }
        a.recycle();
        return color;
    }

    /** A style or another resource that the theme names, or 0. */
    public static int style(Context context, int attribute) {
        TypedArray a = context.obtainStyledAttributes(new int[] {attribute});
        int id = a.getResourceId(0, 0);
        a.recycle();
        return id;
    }

    /** A picture of the theme, or null. */
    public static Drawable drawable(Context context, int attribute) {
        TypedArray a = context.obtainStyledAttributes(new int[] {attribute});
        Drawable picture = a.getDrawable(0);
        a.recycle();
        return picture;
    }

    public static int accent(Context context) { return color(context, android.R.attr.colorAccent, 0xff2f7f86); }
    public static int dp(float points) { return Math.round(points * Host.density()); }

    /** The colour with a part of its strength. */
    public static int faint(int color, float part) {
        return color & 0xffffff | Math.round((color >>> 24) * part) << 24;
    }

    /** A colour between two others. */
    public static int mix(int a, int b, float part) {
        int out = 0;
        for (int shift = 24; shift >= 0; shift -= 8) {
            int from = a >>> shift & 255, to = b >>> shift & 255;
            out |= Math.round(from + (to - from) * part) << shift;
        }
        return out;
    }
}
