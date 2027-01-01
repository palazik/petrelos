// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.MaskFilter;
import android.text.TextPaint;

public class MaskFilterSpan extends CharacterStyle implements UpdateAppearance {
    private final MaskFilter filter;

    public MaskFilterSpan(MaskFilter filter) {
        this.filter = filter;
    }

    public MaskFilter getMaskFilter() { return filter; }
    public void updateDrawState(TextPaint paint) { paint.setMaskFilter(filter); }
    public String toString() { return "MaskFilterSpan{filter=" + filter + "}"; }
}
