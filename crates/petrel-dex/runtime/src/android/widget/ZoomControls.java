// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import petrel.Glyph;
import petrel.Looks;

@Deprecated
public class ZoomControls extends LinearLayout {
    private final ZoomButton in, out;

    public ZoomControls(Context context) { this(context, null); }

    public ZoomControls(Context context, AttributeSet attrs) {
        super(context, attrs);
        setFocusable(false);
        setBackground(Looks.picture(context, "popup"));
        out = button(context, Glyph.MINUS, "Zoom out");
        in = button(context, Glyph.PLUS, "Zoom in");
    }

    private ZoomButton button(Context context, int sign, String says) {
        ZoomButton one = new ZoomButton(context);
        one.setImageDrawable(new Glyph(sign, 24, Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024)));
        one.setScaleType(ImageView.ScaleType.CENTER);
        one.setBackground(Looks.picture(context, "pressed"));
        one.setContentDescription(says);
        addView(one, new LayoutParams(Looks.dp(56), Looks.dp(48)));
        return one;
    }

    public void setOnZoomInClickListener(OnClickListener listener) { in.setOnClickListener(listener); }
    public void setOnZoomOutClickListener(OnClickListener listener) { out.setOnClickListener(listener); }

    public void setZoomSpeed(long speed) {
        in.setZoomSpeed(speed);
        out.setZoomSpeed(speed);
    }

    /** The map below must not move with a touch beside the buttons. */
    @Override public boolean onTouchEvent(MotionEvent event) { return true; }

    public void show() { fade(VISIBLE, 1); }
    public void hide() { fade(GONE, 0); }

    private void fade(int visibility, float alpha) {
        if (visibility == VISIBLE) setVisibility(VISIBLE);
        animate().alpha(alpha).setDuration(200).withEndAction(() -> setVisibility(visibility)).start();
    }

    public void setIsZoomInEnabled(boolean isEnabled) { in.setEnabled(isEnabled); }
    public void setIsZoomOutEnabled(boolean isEnabled) { out.setEnabled(isEnabled); }
    @Override public boolean hasFocus() { return in != null && in.hasFocus() || out != null && out.hasFocus(); }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ZoomControls"; }
}
