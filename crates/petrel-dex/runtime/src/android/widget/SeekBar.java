// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.AttributeSet;
import petrel.Looks;

public class SeekBar extends AbsSeekBar {
    public interface OnSeekBarChangeListener {
        void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser);
        void onStartTrackingTouch(SeekBar seekBar);
        void onStopTrackingTouch(SeekBar seekBar);
    }

    private static final int[] LOOK = {android.R.attr.progressDrawable, android.R.attr.thumb, android.R.attr.padding, android.R.attr.paddingLeft,
        android.R.attr.paddingStart, android.R.attr.paddingTop, android.R.attr.focusable};

    private OnSeekBarChangeListener listener;

    public SeekBar(Context context) { this(context, null); }
    public SeekBar(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.seekBarStyle); }
    public SeekBar(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public SeekBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        if (!a.hasValue(6)) setFocusable(true);
        if (Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.seekBarStyle)) {
            if (!a.hasValue(0) && !Looks.said(attrs, android.R.attr.progressDrawable)) setProgressDrawable(Looks.picture(context, "progress"));
            if (!a.hasValue(1) && !Looks.said(attrs, android.R.attr.thumb)) {
                int kept = getThumbOffset();
                setThumb(thumb(context));
                if (Looks.said(attrs, android.R.attr.thumbOffset)) setThumbOffset(kept);
            }
            if (!a.hasValue(2)) {
                boolean sides = !a.hasValue(3) && !a.hasValue(4), ends = !a.hasValue(5);
                setPadding(sides ? Looks.dp(16) : getPaddingLeft(), ends ? Looks.dp(8) : getPaddingTop(),
                    sides ? Looks.dp(16) : getPaddingRight(), ends ? Looks.dp(8) : getPaddingBottom());
            }
        }
        a.recycle();
    }

    private static Drawable thumb(Context context) {
        int accent = Looks.accent(context);
        StateListDrawable out = new StateListDrawable();
        out.addState(new int[] {-android.R.attr.state_enabled}, dot(Looks.faint(accent, 0.5f), 5));
        out.addState(new int[] {android.R.attr.state_pressed}, dot(accent, 1));
        out.addState(new int[0], dot(accent, 3));
        return out;
    }

    private static Drawable dot(int color, float room) {
        GradientDrawable out = new GradientDrawable();
        out.setShape(GradientDrawable.OVAL);
        out.setColor(color);
        int inset = Looks.dp(room), size = Looks.dp(24) - 2 * inset;
        out.setSize(size, size);
        return new InsetDrawable(out, inset);
    }

    @Override void onProgressRefresh(float scale, boolean fromUser, int progress) {
        super.onProgressRefresh(scale, fromUser, progress);
        if (listener != null) listener.onProgressChanged(this, progress, fromUser);
    }

    public void setOnSeekBarChangeListener(OnSeekBarChangeListener l) { listener = l; }

    @Override void onStartTrackingTouch() {
        super.onStartTrackingTouch();
        if (listener != null) listener.onStartTrackingTouch(this);
    }

    @Override void onStopTrackingTouch() {
        super.onStopTrackingTouch();
        if (listener != null) listener.onStopTrackingTouch(this);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.SeekBar"; }
}
