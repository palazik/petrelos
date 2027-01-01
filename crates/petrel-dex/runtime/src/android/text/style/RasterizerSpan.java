// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Rasterizer;
import android.text.TextPaint;

public class RasterizerSpan extends CharacterStyle implements UpdateAppearance {
    private final Rasterizer rasterizer;

    public RasterizerSpan(Rasterizer r) {
        rasterizer = r;
    }

    public Rasterizer getRasterizer() { return rasterizer; }
    public void updateDrawState(TextPaint paint) { paint.setRasterizer(rasterizer); }
}
