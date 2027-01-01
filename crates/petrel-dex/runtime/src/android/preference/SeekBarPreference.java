// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import petrel.Looks;

/** Not part of the public API, but XML files of apps name it all the same. */
public class SeekBarPreference extends Preference implements SeekBar.OnSeekBarChangeListener {
    private static final int[] LOOK = {android.R.attr.max};
    private int progress, max;
    private boolean tracking;

    public SeekBarPreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        max = look.getInt(0, 100);
        look.recycle();
    }

    public SeekBarPreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public SeekBarPreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.preferenceStyle); }
    public SeekBarPreference(Context context) { this(context, null); }

    void petrelWidget(ViewGroup frame) {
        SeekBar bar = new SeekBar(getContext());
        bar.setId(android.R.id.progress);
        frame.addView(bar, Looks.dp(160), -2);
    }

    protected void onBindView(View view) {
        super.onBindView(view);
        View bar = view.findViewById(android.R.id.progress);
        if (!(bar instanceof SeekBar)) return;
        SeekBar own = (SeekBar) bar;
        own.setOnSeekBarChangeListener(null);
        own.setMax(max);
        own.setProgress(progress);
        own.setEnabled(isEnabled());
        own.setOnSeekBarChangeListener(this);
    }

    public void setMax(int max) {
        if (max == this.max) return;
        this.max = max;
        notifyChanged();
    }

    public void setProgress(int progress) { setProgress(progress, true); }

    private void setProgress(int progress, boolean tell) {
        progress = Math.max(0, Math.min(progress, max));
        if (progress == this.progress) return;
        this.progress = progress;
        persistInt(progress);
        if (tell) notifyChanged();
    }

    public int getProgress() { return progress; }

    private void sync(SeekBar bar) {
        int value = bar.getProgress();
        if (value == progress) return;
        if (callChangeListener(value)) setProgress(value, false);
        else bar.setProgress(progress);
    }

    public void onProgressChanged(SeekBar bar, int value, boolean user) { if (user && !tracking) sync(bar); }
    public void onStartTrackingTouch(SeekBar bar) { tracking = true; }

    public void onStopTrackingTouch(SeekBar bar) {
        tracking = false;
        sync(bar);
    }

    protected Object onGetDefaultValue(TypedArray look, int index) { return look.getInt(index, 0); }
    protected void onSetInitialValue(boolean restore, Object value) { setProgress(restore ? getPersistedInt(progress) : (Integer) value); }

    protected Parcelable onSaveInstanceState() {
        Parcelable state = super.onSaveInstanceState();
        return isPersistent() ? state : new Kept(state, progress);
    }

    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof Kept)) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(((Kept) state).getSuperState());
        setProgress((Integer) ((Kept) state).value);
    }
}
