// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import java.util.HashMap;
import java.util.Locale;

public class DigitsKeyListener extends NumberKeyListener {
    private static final DigitsKeyListener[] ALL = new DigitsKeyListener[4];
    private static final HashMap<String, DigitsKeyListener> OWN = new HashMap<>();

    private char[] fine;
    private final boolean sign, decimal;
    /** Whether only these letters were named, and not what they are for. */
    private boolean named;

    @Deprecated
    public DigitsKeyListener() {
        this(null, false, false);
    }

    @Deprecated
    public DigitsKeyListener(boolean sign, boolean decimal) {
        this(null, sign, decimal);
    }

    public DigitsKeyListener(Locale locale) {
        this(locale, false, false);
    }

    /** The digits are the same everywhere here. */
    public DigitsKeyListener(Locale locale, boolean sign, boolean decimal) {
        this.sign = sign;
        this.decimal = decimal;
        fine = ("0123456789" + (sign ? "-+" : "") + (decimal ? "." : "")).toCharArray();
    }

    protected char[] getAcceptedChars() { return fine; }
    @Deprecated
    public static DigitsKeyListener getInstance() { return getInstance(false, false); }
    @Deprecated
    public static DigitsKeyListener getInstance(boolean sign, boolean decimal) { return getInstance(null, sign, decimal); }
    public static DigitsKeyListener getInstance(Locale locale) { return getInstance(locale, false, false); }

    public static DigitsKeyListener getInstance(Locale locale, boolean sign, boolean decimal) {
        int at = (sign ? 1 : 0) | (decimal ? 2 : 0);
        if (ALL[at] == null) ALL[at] = new DigitsKeyListener(locale, sign, decimal);
        return ALL[at];
    }

    public static DigitsKeyListener getInstance(Locale locale, DigitsKeyListener like) { return like.named ? like : getInstance(locale, like.sign, like.decimal); }

    public static DigitsKeyListener getInstance(String accepted) {
        synchronized (OWN) {
            DigitsKeyListener out = OWN.get(accepted);
            if (out == null) {
                out = new DigitsKeyListener();
                out.fine = accepted.toCharArray();
                out.named = true;
                OWN.put(accepted, out);
            }
            return out;
        }
    }

    public int getInputType() {
        boolean minus = sign, point = decimal;
        if (named) {
            // A keyboard for numbers only has these.
            for (char c : fine) {
                if (c == '-' || c == '+') minus = true;
                else if (c == '.' || c == ',') point = true;
                else if (c < '0' || c > '9') return InputType.TYPE_CLASS_TEXT;
            }
        }
        return InputType.TYPE_CLASS_NUMBER | (minus ? InputType.TYPE_NUMBER_FLAG_SIGNED : 0) | (point ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0);
    }

    /** One sign, and that in front; and one point. */
    public CharSequence filter(CharSequence source, int start, int end, Spanned into, int from, int to) {
        CharSequence fit = super.filter(source, start, end, into, from, to);
        if (named || !sign && !decimal) return fit;
        if (fit != null) {
            source = fit;
            start = 0;
            end = fit.length();
        }
        boolean signed = false, pointed = false;
        for (int i = 0; i < into.length(); i++) {
            if (i >= from && i < to) continue;
            char c = into.charAt(i);
            if (c == '-' || c == '+') signed = true;
            if (c == '.') pointed = true;
            // Nothing comes before the sign.
            if ((c == '-' || c == '+') && i >= to && end > start) return "";
        }
        SpannableStringBuilder less = null;
        for (int i = end - 1; i >= start; i--) {
            char c = source.charAt(i);
            boolean bad = false;
            if (c == '-' || c == '+') bad = signed || i != start || from != 0;
            else if (c == '.') bad = pointed;
            if (c == '.') pointed = true;
            if (!bad) continue;
            if (end == start + 1) return "";
            if (less == null) less = new SpannableStringBuilder(source, start, end);
            less.delete(i - start, i - start + 1);
        }
        return less != null ? less : fit;
    }
}
