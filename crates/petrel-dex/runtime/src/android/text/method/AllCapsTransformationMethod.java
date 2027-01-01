// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.content.Context;
import android.graphics.Rect;
import android.text.SpannableString;
import android.text.Spanned;
import android.view.View;
import java.util.Locale;

/** Shows all in capital letters. */
public class AllCapsTransformationMethod implements TransformationMethod2 {
    private boolean enabled;
    private final Locale locale;

    public AllCapsTransformationMethod(Context context) {
        locale = context.getResources().getConfiguration().getLocales().get(0);
    }

    public CharSequence getTransformation(CharSequence source, View view) {
        if (source == null) return null;
        // One that is edited has to keep its length, and that cannot be promised.
        if (!enabled) return source;
        String text = source.toString(), large = text.toUpperCase(locale);
        if (large.equals(text)) return source;
        if (!(source instanceof Spanned)) return large;
        Spanned spanned = (Spanned) source;
        SpannableString out = new SpannableString(large);
        boolean same = large.length() == text.length();
        for (Object span : spanned.getSpans(0, text.length(), Object.class)) {
            int start = spanned.getSpanStart(span), end = spanned.getSpanEnd(span);
            if (span instanceof android.text.NoCopySpan) continue;
            out.setSpan(span, same ? start : Math.min(large.length(), text.substring(0, start).toUpperCase(locale).length()),
                same ? end : Math.min(large.length(), text.substring(0, end).toUpperCase(locale).length()), spanned.getSpanFlags(span));
        }
        return out;
    }

    public void onFocusChanged(View view, CharSequence source, boolean focused, int direction, Rect before) {}
    public void setLengthChangesAllowed(boolean allowed) { enabled = allowed; }
}
