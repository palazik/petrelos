// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.SystemClock;
import android.text.format.DateUtils;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;
import java.util.Formatter;
import java.util.IllegalFormatException;
import java.util.Locale;

public class Chronometer extends TextView {
    public interface OnChronometerTickListener {
        void onChronometerTick(Chronometer chronometer);
    }

    private static final int[] LOOK = {android.R.attr.format, android.R.attr.countDown};

    private long base;
    private boolean started, visible, running, down;
    private String format;
    private final StringBuilder time = new StringBuilder(8);
    private OnChronometerTickListener listener;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            write();
            tell();
            next();
        }
    };

    public Chronometer(Context context) { this(context, null, 0); }
    public Chronometer(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public Chronometer(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public Chronometer(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        format = a.getString(0);
        down = a.getBoolean(1, false);
        a.recycle();
        base = SystemClock.elapsedRealtime();
        write();
    }

    public void setCountDown(boolean countDown) { down = countDown; write(); }
    public boolean isCountDown() { return down; }
    public boolean isTheFinalCountDown() { return false; }

    public void setBase(long base) {
        this.base = base;
        tell();
        write();
    }

    public long getBase() { return base; }

    public void setFormat(String format) {
        this.format = format;
        write();
    }

    public String getFormat() { return format; }
    public void setOnChronometerTickListener(OnChronometerTickListener listener) { this.listener = listener; }
    public OnChronometerTickListener getOnChronometerTickListener() { return listener; }
    public void start() { setStarted(true); }
    public void stop() { setStarted(false); }

    public void setStarted(boolean started) {
        this.started = started;
        check();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        visible = false;
        check();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        visible = visibility == VISIBLE;
        check();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        check();
    }

    private void tell() { if (listener != null) listener.onChronometerTick(this); }

    private void write() {
        long now = SystemClock.elapsedRealtime(), seconds = down ? Math.floorDiv(base - now + 999, 1000L) : (now - base) / 1000;
        boolean before = seconds < 0;
        String text = DateUtils.formatElapsedTime(time, Math.abs(seconds));
        if (before) text = "-" + text;
        if (format != null) {
            try {
                text = new Formatter(Locale.getDefault()).format(format, text).toString();
            } catch (IllegalFormatException e) {
                Log.w("Chronometer", "Illegal format string: " + format);
                format = null;
            }
        }
        setText(text);
    }

    private void check() {
        boolean run = visible && started && isShown();
        if (run == running) return;
        running = run;
        if (run) {
            write();
            tell();
            next();
        } else {
            removeCallbacks(tick);
        }
    }

    /** At the next whole second of its own time. */
    private void next() {
        long past = Math.floorMod(SystemClock.elapsedRealtime() - base, 1000L);
        postDelayed(tick, 1001 - past);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.Chronometer"; }
}
