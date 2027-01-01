// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.view.View;

/** The colour that a widget gives to one of its pictures. */
public final class Tint {
    public ColorStateList list;
    public PorterDuff.Mode mode;

    public void read(TypedArray a, int color, int way) {
        if (a.hasValue(color)) list = a.getColorStateList(color);
        if (a.hasValue(way)) mode = Drawable.parseTintMode(a.getInt(way, -1), null);
    }

    /** The picture in this colour. It is another one than before if it was shared. */
    public Drawable on(Drawable picture, View owner) {
        if (picture == null || list == null && mode == null) return picture;
        Drawable out = picture.mutate();
        if (list != null) out.setTintList(list);
        if (mode != null) out.setTintMode(mode);
        if (out.isStateful() && owner != null) out.setState(owner.getDrawableState());
        return out;
    }

    public static PorterDuff.Mode old(BlendMode mode) { return mode == null ? null : mode.petrelMode(); }

    public BlendMode blend() {
        if (mode == null) return null;
        for (BlendMode one : BlendMode.values()) if (one.petrelMode() == mode) return one;
        return null;
    }
}
