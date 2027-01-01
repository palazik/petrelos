// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.text.TextPaint;

public abstract class CharacterStyle {
    private static class Passthrough extends CharacterStyle {
        private final CharacterStyle style;

        Passthrough(CharacterStyle style) {
            this.style = style;
        }

        public void updateDrawState(TextPaint paint) { style.updateDrawState(paint); }
        public CharacterStyle getUnderlying() { return style.getUnderlying(); }
    }

    public abstract void updateDrawState(TextPaint paint);

    /** The same style as another thing, so that one can be set twice on a text. */
    public static CharacterStyle wrap(CharacterStyle style) {
        return style instanceof MetricAffectingSpan ? new MetricAffectingSpan.Passthrough((MetricAffectingSpan) style) : new Passthrough(style);
    }

    public CharacterStyle getUnderlying() { return this; }
}
