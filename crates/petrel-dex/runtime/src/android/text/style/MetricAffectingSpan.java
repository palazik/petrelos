// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.text.TextPaint;

public abstract class MetricAffectingSpan extends CharacterStyle implements UpdateLayout {
    static class Passthrough extends MetricAffectingSpan {
        private final MetricAffectingSpan style;

        Passthrough(MetricAffectingSpan style) {
            this.style = style;
        }

        public void updateDrawState(TextPaint paint) { style.updateDrawState(paint); }
        public void updateMeasureState(TextPaint paint) { style.updateMeasureState(paint); }
        public MetricAffectingSpan getUnderlying() { return style.getUnderlying(); }
    }

    public abstract void updateMeasureState(TextPaint paint);
    public MetricAffectingSpan getUnderlying() { return this; }
}
