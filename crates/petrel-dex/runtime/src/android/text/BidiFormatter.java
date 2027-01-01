// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import java.util.Locale;

/** Puts marks around texts that are read the other way than what they stand in. */
public final class BidiFormatter {
    private static final String LRE = "\u202a", RLE = "\u202b", PDF = "\u202c", LRM = "\u200e", RLM = "\u200f";

    public static final class Builder {
        private boolean rtl, reset = true;
        private TextDirectionHeuristic way = TextDirectionHeuristics.FIRSTSTRONG_LTR;

        public Builder() {
            this(Locale.getDefault());
        }

        public Builder(boolean rtl) {
            this.rtl = rtl;
        }

        public Builder(Locale locale) {
            rtl = TextUtils.getLayoutDirectionFromLocale(locale) == 1;
        }

        public Builder stereoReset(boolean on) {
            reset = on;
            return this;
        }

        public Builder setTextDirectionHeuristic(TextDirectionHeuristic way) {
            this.way = way;
            return this;
        }

        public BidiFormatter build() { return new BidiFormatter(rtl, reset, way); }
    }

    private final boolean rtl, reset;
    private final TextDirectionHeuristic way;

    private BidiFormatter(boolean rtl, boolean reset, TextDirectionHeuristic way) {
        this.rtl = rtl;
        this.reset = reset;
        this.way = way;
    }

    public static BidiFormatter getInstance() { return new Builder().build(); }
    public static BidiFormatter getInstance(boolean rtl) { return new Builder(rtl).build(); }
    public static BidiFormatter getInstance(Locale locale) { return new Builder(locale).build(); }
    public boolean isRtlContext() { return rtl; }
    public boolean getStereoReset() { return reset; }

    /** The direction of the first (1) or last (-1) letter that has one. */
    private static int edge(CharSequence text, int step) {
        for (int i = step > 0 ? 0 : text.length() - 1; i >= 0 && i < text.length(); i += step) {
            int strong = TextDirectionHeuristics.strong(text.charAt(i));
            if (strong != 0) return strong;
        }
        return 0;
    }

    private String mark(boolean other, int edge) {
        if (!rtl && (other || edge > 0)) return LRM;
        return rtl && (!other || edge < 0) ? RLM : "";
    }

    public String markAfter(CharSequence text, TextDirectionHeuristic way) { return mark(way.isRtl(text, 0, text.length()), edge(text, -1)); }
    public String markBefore(CharSequence text, TextDirectionHeuristic way) { return mark(way.isRtl(text, 0, text.length()), edge(text, 1)); }
    public boolean isRtl(String text) { return way.isRtl(text, 0, text.length()); }
    public boolean isRtl(CharSequence text) { return way.isRtl(text, 0, text.length()); }

    public CharSequence unicodeWrap(CharSequence text, TextDirectionHeuristic way, boolean isolate) {
        if (text == null) return null;
        boolean other = way.isRtl(text, 0, text.length());
        SpannableStringBuilder out = new SpannableStringBuilder();
        if (reset && isolate) out.append(markBefore(text, other ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR));
        if (other != rtl) out.append(other ? RLE : LRE).append(text).append(PDF);
        else out.append(text);
        if (isolate) out.append(markAfter(text, other ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR));
        return out;
    }

    public String unicodeWrap(String text, TextDirectionHeuristic way, boolean isolate) { return text == null ? null : unicodeWrap((CharSequence) text, way, isolate).toString(); }
    public String unicodeWrap(String text, TextDirectionHeuristic way) { return unicodeWrap(text, way, true); }
    public CharSequence unicodeWrap(CharSequence text, TextDirectionHeuristic way) { return unicodeWrap(text, way, true); }
    public String unicodeWrap(String text, boolean isolate) { return unicodeWrap(text, way, isolate); }
    public CharSequence unicodeWrap(CharSequence text, boolean isolate) { return unicodeWrap(text, way, isolate); }
    public String unicodeWrap(String text) { return unicodeWrap(text, way, true); }
    public CharSequence unicodeWrap(CharSequence text) { return unicodeWrap(text, way, true); }
}
