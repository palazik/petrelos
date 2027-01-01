// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;

@Deprecated
public class DigitalClock extends TextView {
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            String format = android.text.format.DateFormat.is24HourFormat(getContext()) ? "k:mm:ss" : "h:mm:ss aa";
            long now = System.currentTimeMillis();
            setText(android.text.format.DateFormat.format(format, now));
            postDelayed(this, 1000 - now % 1000);
        }
    };

    public DigitalClock(Context context) { this(context, null); }
    public DigitalClock(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        tick.run();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(tick);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.DigitalClock"; }
}
