// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import petrel.Looks;

/** What rows look like if neither the app nor its theme has a layout for them. */
final class Rows {
    private Rows() {}

    private static TextView text(Context context, int id, float size, int color) {
        TextView out = new TextView(context);
        out.setId(id);
        out.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        out.setTextColor(Looks.color(context, color, 0xff808080));
        return out;
    }

    static View row(Context context) {
        LinearLayout out = new LinearLayout(context);
        out.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
        out.setGravity(Gravity.CENTER_VERTICAL);
        out.setMinimumHeight(Looks.dp(56));
        out.setPaddingRelative(Looks.dp(20), 0, Looks.dp(20), 0);
        LinearLayout frame = new LinearLayout(context);
        frame.setId(android.R.id.icon_frame);
        frame.setMinimumWidth(Looks.dp(52));
        frame.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(context);
        icon.setId(android.R.id.icon);
        icon.setAdjustViewBounds(true);
        icon.setMaxWidth(Looks.dp(40));
        icon.setMaxHeight(Looks.dp(40));
        frame.addView(icon, -2, -2);
        out.addView(frame, -2, -2);
        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(0, Looks.dp(14), 0, Looks.dp(14));
        TextView title = text(context, android.R.id.title, 16, android.R.attr.textColorPrimary);
        title.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(title, -2, -2);
        TextView summary = text(context, android.R.id.summary, 14, android.R.attr.textColorSecondary);
        summary.setMaxLines(10);
        summary.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(summary, -2, -2);
        out.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout widget = new LinearLayout(context);
        widget.setId(android.R.id.widget_frame);
        widget.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        widget.setPaddingRelative(Looks.dp(16), 0, 0, 0);
        out.addView(widget, -2, -1);
        return out;
    }

    static View category(Context context) {
        TextView out = text(context, android.R.id.title, 14, android.R.attr.textColorPrimary);
        out.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
        out.setTextColor(Looks.accent(context));
        out.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        out.setPaddingRelative(Looks.dp(20), Looks.dp(20), Looks.dp(20), Looks.dp(8));
        return out;
    }

    /** The inside of a dialog: a message above what the preference puts below it. */
    static View dialog(Context context) {
        LinearLayout out = new LinearLayout(context);
        out.setId(android.R.id.custom);
        out.setOrientation(LinearLayout.VERTICAL);
        out.setPadding(Looks.dp(20), Looks.dp(8), Looks.dp(20), Looks.dp(8));
        TextView message = text(context, android.R.id.message, 15, android.R.attr.textColorSecondary);
        message.setPadding(0, 0, 0, Looks.dp(8));
        out.addView(message, -1, -2);
        return out;
    }

    static FrameLayout frame(ViewGroup from) {
        FrameLayout out = new FrameLayout(from.getContext());
        from.addView(out, -2, -2);
        return out;
    }
}
