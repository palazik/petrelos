// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.text.TextPaint;
import android.view.View;

public abstract class ClickableSpan extends CharacterStyle implements UpdateAppearance {
    private static int last;
    private final int id = last++;

    public abstract void onClick(View widget);
    public int getId() { return id; }
    public String toString() { return "ClickableSpan{}"; }

    public void updateDrawState(TextPaint paint) {
        paint.setColor(paint.linkColor);
        paint.setUnderlineText(true);
    }
}
