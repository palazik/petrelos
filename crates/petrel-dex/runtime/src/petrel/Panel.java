// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

/** The inside of an alert: a title, a text or a list or something else, and up to three buttons. */
public final class Panel {
    private final Context context;
    private final DialogInterface dialog;
    private final Window window;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Button[] buttons = new Button[3];
    private final CharSequence[] labels = new CharSequence[3];
    private final Drawable[] icons = new Drawable[3];
    private final Message[] messages = new Message[3];
    public CharSequence title, message;
    public Drawable icon;
    public View titleView, view;
    public int layout, left, top, right, bottom, checked = -1;
    public boolean spaced, full;
    public ListView list;
    public ListAdapter adapter;
    private TextView titleText, messageText;
    private ImageView iconImage;
    private LinearLayout head, all;
    private boolean installed;

    public Panel(Context context, DialogInterface dialog, Window window) {
        this.context = context;
        this.dialog = dialog;
        this.window = window;
        window.requestFeature(Window.FEATURE_NO_TITLE);
    }

    /** `which` is -1, -2 or -3, as in `DialogInterface`. */
    public void button(int which, CharSequence label, DialogInterface.OnClickListener listener, Message message, Drawable icon) {
        int at = -which - 1;
        if (at < 0 || at > 2) throw new IllegalArgumentException("Button does not exist");
        labels[at] = label;
        icons[at] = icon;
        messages[at] = message != null ? message : listener == null ? null : Message.obtain(handler, () -> listener.onClick(dialog, which));
        if (installed) fillButton(at);
    }

    public Button button(int which) { return which < 0 && which >= -3 ? buttons[-which - 1] : null; }

    public void title(CharSequence title) {
        this.title = title;
        if (!installed || titleText == null) return;
        titleText.setText(title);
        head.setVisibility(hasHead() ? View.VISIBLE : View.GONE);
    }

    public void message(CharSequence message) {
        this.message = message;
        if (messageText == null) return;
        messageText.setText(message);
        messageText.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    public void icon(Drawable icon) {
        this.icon = icon;
        if (iconImage == null) return;
        iconImage.setImageDrawable(icon);
        iconImage.setVisibility(icon == null ? View.GONE : View.VISIBLE);
    }

    private boolean hasHead() { return title != null && title.length() > 0 || icon != null; }

    private TextView text(float size, int color) {
        TextView out = new TextView(context);
        out.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        out.setTextColor(color);
        return out;
    }

    public void install() {
        int ink = Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024), soft = Looks.color(context, android.R.attr.textColorSecondary, 0xff5c646d);
        int edge = Looks.dp(24);
        all = new LinearLayout(context);
        all.setOrientation(LinearLayout.VERTICAL);
        head = new LinearLayout(context);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(edge, Looks.dp(20), edge, Looks.dp(8));
        if (titleView != null) {
            all.addView(titleView, new LinearLayout.LayoutParams(-1, -2));
        } else {
            iconImage = new ImageView(context);
            iconImage.setId(android.R.id.icon);
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(Looks.dp(28), Looks.dp(28));
            place.setMarginEnd(Looks.dp(12));
            head.addView(iconImage, place);
            titleText = text(19, ink);
            titleText.setId(android.R.id.title);
            titleText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            titleText.setMaxLines(2);
            titleText.setEllipsize(android.text.TextUtils.TruncateAt.END);
            head.addView(titleText, new LinearLayout.LayoutParams(0, -2, 1));
            all.addView(head, new LinearLayout.LayoutParams(-1, -2));
            icon(icon);
            titleText.setText(title);
            head.setVisibility(hasHead() ? View.VISIBLE : View.GONE);
        }
        boolean above = titleView != null || hasHead();
        if (list != null && adapter != null) {
            if (message != null) addMessage(all, soft, above);
            list.setAdapter(adapter);
            if (checked >= 0) {
                list.setItemChecked(checked, true);
                list.setSelection(checked);
            }
            if (!above) list.setPadding(0, Looks.dp(12), 0, Looks.dp(4));
            all.addView(list, new LinearLayout.LayoutParams(-1, -2, 1));
        } else if (message != null || view == null && layout == 0) {
            ScrollView scroll = new ScrollView(context);
            LinearLayout inner = new LinearLayout(context);
            inner.setOrientation(LinearLayout.VERTICAL);
            addMessage(inner, soft, above);
            scroll.addView(inner, new FrameLayout.LayoutParams(-1, -2));
            all.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));
        }
        View own = view != null ? view : layout != 0 ? LayoutInflater.from(context).inflate(layout, all, false) : null;
        if (own != null) {
            FrameLayout frame = new FrameLayout(context);
            frame.setId(android.R.id.custom);
            if (spaced) frame.setPadding(left, top, right, bottom);
            if (own.getParent() instanceof ViewGroup) ((ViewGroup) own.getParent()).removeView(own);
            frame.addView(own, new FrameLayout.LayoutParams(-1, full ? -1 : -2));
            all.addView(frame, new LinearLayout.LayoutParams(-1, -2, list != null && adapter != null ? 0 : 1));
        }
        if (own == null || !types(own)) window.setFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM, WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        row.setPadding(Looks.dp(12), Looks.dp(4), Looks.dp(12), Looks.dp(10));
        int accent = Looks.accent(context);
        // The one for "neither" stands apart, and "yes" is the last.
        for (int at : new int[] {2, 1, 0}) {
            Button one = new Button(context, null, android.R.attr.buttonBarButtonStyle);
            one.setId(at == 0 ? android.R.id.button1 : at == 1 ? android.R.id.button2 : android.R.id.button3);
            one.setTextColor(ColorStateList.valueOf(accent));
            one.setOnClickListener(click -> click(at));
            buttons[at] = one;
            row.addView(one, new LinearLayout.LayoutParams(-2, -2));
            fillButton(at);
            if (at == 2) row.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1));
        }
        boolean any = false;
        for (CharSequence one : labels) any |= one != null && one.length() > 0;
        row.setVisibility(any ? View.VISIBLE : View.GONE);
        all.addView(row, new LinearLayout.LayoutParams(-1, -2));
        if (!any) all.setPadding(0, 0, 0, Looks.dp(12));
        this.row = row;
        installed = true;
        window.setContentView(all);
        window.setLayout(Math.min(Host.width() - Looks.dp(40), Looks.dp(420)), WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout row;

    private void addMessage(LinearLayout to, int color, boolean above) {
        messageText = text(15, color);
        messageText.setId(android.R.id.message);
        messageText.setPadding(Looks.dp(24), above ? Looks.dp(4) : Looks.dp(24), Looks.dp(24), Looks.dp(12));
        messageText.setLineSpacing(Looks.dp(2), 1);
        to.addView(messageText, new LinearLayout.LayoutParams(-1, -2));
        message(message);
    }

    private static boolean types(View view) {
        if (view.onCheckIsTextEditor()) return true;
        for (int i = 0; view instanceof ViewGroup && i < ((ViewGroup) view).getChildCount(); i++) if (types(((ViewGroup) view).getChildAt(i))) return true;
        return false;
    }

    private void fillButton(int at) {
        boolean has = labels[at] != null && labels[at].length() > 0;
        buttons[at].setText(labels[at]);
        if (icons[at] != null) buttons[at].setCompoundDrawablesWithIntrinsicBounds(icons[at], null, null, null);
        buttons[at].setVisibility(has ? View.VISIBLE : View.GONE);
        if (has && row != null) row.setVisibility(View.VISIBLE);
    }

    private void click(int at) {
        if (messages[at] != null) Message.obtain(messages[at]).sendToTarget();
        handler.post(dialog::dismiss);
    }
}
