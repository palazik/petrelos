// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

@Deprecated
public class ZoomButton extends ImageButton implements View.OnLongClickListener {
    private long pace = 1000;
    private boolean held;
    private final Runnable repeat = new Runnable() {
        @Override public void run() {
            if (!held || !hasOnClickListeners() || !isEnabled()) return;
            callOnClick();
            postDelayed(this, pace);
        }
    };

    public ZoomButton(Context context) { this(context, null); }
    public ZoomButton(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public ZoomButton(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public ZoomButton(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setOnLongClickListener(this);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_CANCEL || event.getAction() == MotionEvent.ACTION_UP) held = false;
        return super.onTouchEvent(event);
    }

    public void setZoomSpeed(long speed) { pace = speed; }

    @Override public boolean onLongClick(View v) {
        held = true;
        post(repeat);
        return true;
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        held = false;
        return super.onKeyUp(keyCode, event);
    }

    @Override public void setEnabled(boolean enabled) {
        if (!enabled) setPressed(false);
        super.setEnabled(enabled);
    }

    @Override public boolean dispatchUnhandledMove(View focused, int direction) {
        clearFocus();
        return super.dispatchUnhandledMove(focused, direction);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ZoomButton"; }
}
