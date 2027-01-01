// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.text.NumberFormat;
import petrel.Looks;

public class ProgressDialog extends AlertDialog {
    public static final int STYLE_SPINNER = 0, STYLE_HORIZONTAL = 1;

    private ProgressBar bar;
    private TextView text, count;
    private int style, most = 100, now, second;
    private boolean unknown, started;
    private CharSequence message;
    private Drawable drawable, unknownDrawable;
    private String numbers = "%1d/%2d";
    private NumberFormat percent = NumberFormat.getPercentInstance();

    public ProgressDialog(Context context) {
        super(context);
    }

    public ProgressDialog(Context context, int theme) {
        super(context, theme);
    }

    public static ProgressDialog show(Context context, CharSequence title, CharSequence message) { return show(context, title, message, false); }
    public static ProgressDialog show(Context context, CharSequence title, CharSequence message, boolean unknown) { return show(context, title, message, unknown, false, null); }
    public static ProgressDialog show(Context context, CharSequence title, CharSequence message, boolean unknown, boolean cancelable) { return show(context, title, message, unknown, cancelable, null); }

    public static ProgressDialog show(Context context, CharSequence title, CharSequence message, boolean unknown, boolean cancelable, OnCancelListener listener) {
        ProgressDialog out = new ProgressDialog(context);
        out.setTitle(title);
        out.setMessage(message);
        out.setIndeterminate(unknown);
        out.setCancelable(cancelable);
        out.setOnCancelListener(listener);
        out.show();
        return out;
    }

    protected void onCreate(Bundle saved) {
        Context context = getContext();
        LinearLayout all = new LinearLayout(context);
        int edge = Looks.dp(24);
        all.setPadding(edge, Looks.dp(20), edge, Looks.dp(12));
        text = new TextView(context);
        text.setTextSize(15);
        if (style == STYLE_HORIZONTAL) {
            all.setOrientation(LinearLayout.VERTICAL);
            all.addView(text, new LinearLayout.LayoutParams(-1, -2));
            bar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(-1, -2);
            place.topMargin = Looks.dp(12);
            all.addView(bar, place);
            count = new TextView(context);
            count.setGravity(Gravity.END);
            all.addView(count, new LinearLayout.LayoutParams(-1, -2));
        } else {
            all.setGravity(Gravity.CENTER_VERTICAL);
            bar = new ProgressBar(context);
            all.addView(bar, new LinearLayout.LayoutParams(Looks.dp(40), Looks.dp(40)));
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(0, -2, 1);
            place.setMarginStart(Looks.dp(16));
            all.addView(text, place);
        }
        setView(all);
        if (drawable != null) bar.setProgressDrawable(drawable);
        if (unknownDrawable != null) bar.setIndeterminateDrawable(unknownDrawable);
        bar.setMax(most);
        bar.setProgress(now);
        bar.setSecondaryProgress(second);
        bar.setIndeterminate(unknown);
        setMessage(message);
        count();
        super.onCreate(saved);
    }

    protected void onStart() {
        super.onStart();
        started = true;
    }

    protected void onStop() {
        super.onStop();
        started = false;
    }

    private void count() {
        if (count == null) return;
        count.setVisibility(unknown ? View.INVISIBLE : View.VISIBLE);
        String part = percent == null ? "" : percent.format(most == 0 ? 0 : (double) now / most), whole = numbers == null ? "" : String.format(numbers, now, most);
        count.setText(part.isEmpty() || whole.isEmpty() ? part + whole : part + "   " + whole);
    }

    public void setMessage(CharSequence message) {
        this.message = message;
        if (text != null) text.setText(message);
    }

    public void setProgressStyle(int style) { this.style = style; }

    public void setProgress(int value) {
        now = Math.max(0, Math.min(value, most));
        if (bar == null) return;
        bar.setProgress(now);
        count();
    }

    public void setSecondaryProgress(int value) {
        second = value;
        if (bar != null) bar.setSecondaryProgress(value);
    }

    public int getProgress() { return bar != null ? bar.getProgress() : now; }
    public int getSecondaryProgress() { return bar != null ? bar.getSecondaryProgress() : second; }
    public int getMax() { return bar != null ? bar.getMax() : most; }

    public void setMax(int most) {
        this.most = most;
        if (bar == null) return;
        bar.setMax(most);
        count();
    }

    public void incrementProgressBy(int step) { setProgress(now + step); }
    public void incrementSecondaryProgressBy(int step) { setSecondaryProgress(second + step); }

    public void setProgressDrawable(Drawable drawable) {
        this.drawable = drawable;
        if (bar != null) bar.setProgressDrawable(drawable);
    }

    public void setIndeterminateDrawable(Drawable drawable) {
        unknownDrawable = drawable;
        if (bar != null) bar.setIndeterminateDrawable(drawable);
    }

    public void setIndeterminate(boolean on) {
        unknown = on;
        if (bar != null) bar.setIndeterminate(on);
        count();
    }

    public boolean isIndeterminate() { return bar != null ? bar.isIndeterminate() : unknown; }

    public void setProgressNumberFormat(String format) {
        numbers = format;
        count();
    }

    public void setProgressPercentFormat(NumberFormat format) {
        percent = format;
        count();
    }
}
