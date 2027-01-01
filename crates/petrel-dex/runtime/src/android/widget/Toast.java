// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import java.util.ArrayList;
import petrel.Host;
import petrel.Looks;

/**
 * A short message. PetrelOS itself shows a plain text, in its own way. Only if the app touched the view of the
 * message or brought one of its own there is a window for it.
 */
public class Toast {
    public abstract static class Callback {
        public void onToastShown() {}
        public void onToastHidden() {}
    }

    public static final int LENGTH_SHORT = 0, LENGTH_LONG = 1;
    private static Toast shown;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayList<Callback> callbacks = new ArrayList<>();
    private final Runnable end = this::hide;
    private CharSequence text;
    private boolean plain;
    private View view, added;
    private int duration, gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, x, y = Looks.dp(72);
    private float marginX, marginY;

    public Toast(Context context) { this.context = context; }

    public static Toast makeText(Context context, CharSequence text, int duration) {
        Toast made = new Toast(context);
        made.text = text;
        made.plain = true;
        made.duration = duration;
        return made;
    }

    public static Toast makeText(Context context, int resId, int duration) throws Resources.NotFoundException {
        return makeText(context, context.getResources().getText(resId), duration);
    }

    public void show() {
        if (!plain && view == null) throw new RuntimeException("setView must have been called");
        if (view == null) {
            Host.toast(String.valueOf(text));
            for (Callback one : new ArrayList<>(callbacks)) one.onToastShown();
            return;
        }
        handler.post(this::open);
    }

    private void open() {
        if (shown != null) shown.hide();
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
        WindowManager.LayoutParams p = getWindowParams();
        added = view;
        manager().addView(added, p);
        shown = this;
        handler.postDelayed(end, duration == LENGTH_LONG ? 3500 : duration == LENGTH_SHORT ? 2000 : duration);
        for (Callback one : new ArrayList<>(callbacks)) one.onToastShown();
    }

    private WindowManager manager() { return (WindowManager) context.getSystemService(Context.WINDOW_SERVICE); }

    private void hide() {
        handler.removeCallbacks(end);
        if (added == null) return;
        manager().removeViewImmediate(added);
        added = null;
        if (shown == this) shown = null;
        for (Callback one : new ArrayList<>(callbacks)) one.onToastHidden();
    }

    /** What PetrelOS already shows goes away by itself. */
    public void cancel() {
        handler.removeCallbacksAndMessages(null);
        if (Looper.myLooper() == Looper.getMainLooper()) hide();
        else handler.post(end);
    }

    @Deprecated
    public void setView(View view) { this.view = view; }

    @Deprecated
    public View getView() {
        if (view == null && plain) {
            LinearLayout box = new LinearLayout(context);
            TextView label = new TextView(context);
            label.setId(android.R.id.message);
            label.setText(text);
            label.setTextColor(0xffffffff);
            label.setTextSize(14);
            box.addView(label);
            box.setPadding(Looks.dp(20), Looks.dp(12), Looks.dp(20), Looks.dp(12));
            GradientDrawable back = new GradientDrawable();
            back.setColor(0xf0303438);
            back.setCornerRadius(Looks.dp(22));
            box.setBackground(back);
            view = box;
        }
        return view;
    }

    public void setDuration(int duration) { this.duration = duration; }
    public int getDuration() { return duration; }

    public void setMargin(float horizontalMargin, float verticalMargin) {
        marginX = horizontalMargin;
        marginY = verticalMargin;
    }

    public float getHorizontalMargin() { return marginX; }
    public float getVerticalMargin() { return marginY; }

    public void setGravity(int gravity, int xOffset, int yOffset) {
        this.gravity = gravity;
        x = xOffset;
        y = yOffset;
    }

    public int getGravity() { return gravity; }
    public int getXOffset() { return x; }
    public int getYOffset() { return y; }
    public void addCallback(Callback callback) { callbacks.add(callback); }
    public void removeCallback(Callback callback) { callbacks.remove(callback); }

    public WindowManager.LayoutParams getWindowParams() {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams();
        p.width = p.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        p.format = PixelFormat.TRANSLUCENT;
        p.type = WindowManager.LayoutParams.TYPE_TOAST;
        p.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        p.gravity = gravity;
        p.x = x;
        p.y = y;
        p.horizontalMargin = marginX;
        p.verticalMargin = marginY;
        p.setTitle("Toast");
        return p;
    }

    public void setText(int resId) { setText(context.getText(resId)); }

    public void setText(CharSequence s) {
        if (!plain) throw new RuntimeException("This Toast was not created with Toast.makeText()");
        text = s;
        if (view == null) return;
        TextView label = view.findViewById(android.R.id.message);
        if (label == null) throw new RuntimeException("This Toast was not created with Toast.makeText()");
        label.setText(s);
    }
}
