// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Outline;

public abstract class ViewOutlineProvider {
    public static final ViewOutlineProvider BACKGROUND = new ViewOutlineProvider() {
        public void getOutline(View view, Outline out) {
            if (view.getBackground() != null) view.getBackground().getOutline(out);
            else {
                out.setRect(0, 0, view.getWidth(), view.getHeight());
                out.setAlpha(0);
            }
        }
    };
    public static final ViewOutlineProvider BOUNDS = new ViewOutlineProvider() {
        public void getOutline(View view, Outline out) { out.setRect(0, 0, view.getWidth(), view.getHeight()); }
    };
    public static final ViewOutlineProvider PADDED_BOUNDS = new ViewOutlineProvider() {
        public void getOutline(View view, Outline out) {
            out.setRect(view.getPaddingLeft(), view.getPaddingTop(), view.getWidth() - view.getPaddingRight(), view.getHeight() - view.getPaddingBottom());
        }
    };

    public abstract void getOutline(View view, Outline out);
}
