// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.style.CharacterStyle;
import android.text.style.ReplacementSpan;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class TextUtils {
    public static final int CAP_MODE_CHARACTERS = InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, CAP_MODE_WORDS = InputType.TYPE_TEXT_FLAG_CAP_WORDS,
        CAP_MODE_SENTENCES = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, SAFE_STRING_FLAG_TRIM = 1, SAFE_STRING_FLAG_SINGLE_LINE = 2,
        SAFE_STRING_FLAG_FIRST_LINE = 4;

    public enum TruncateAt { START, MIDDLE, END, MARQUEE, END_SMALL }

    public interface EllipsizeCallback {
        void ellipsized(int start, int end);
    }

    public interface StringSplitter extends Iterable<String> {
        void setString(String text);
    }

    public static class SimpleStringSplitter implements StringSplitter, Iterator<String> {
        private final char border;
        private String text;
        private int at;

        public SimpleStringSplitter(char delimiter) {
            border = delimiter;
        }

        public void setString(String text) {
            this.text = text;
            at = 0;
        }

        public Iterator<String> iterator() { return this; }
        public boolean hasNext() { return at < text.length(); }

        public String next() {
            int end = text.indexOf(border, at);
            if (end < 0) end = text.length();
            String out = text.substring(at, end);
            at = end + 1;
            return out;
        }

        public void remove() { throw new UnsupportedOperationException(); }
    }

    /** Spans and all. */
    public static final Parcelable.Creator<CharSequence> CHAR_SEQUENCE_CREATOR = new Parcelable.Creator<CharSequence>() {
        public CharSequence createFromParcel(Parcel in) { return in.readCharSequence(); }
        public CharSequence[] newArray(int size) { return new CharSequence[size]; }
    };

    static final String DOTS = "\u2026";

    private TextUtils() {}

    public static void writeToParcel(CharSequence text, Parcel out, int flags) {
        out.writeCharSequence(text instanceof Spanned ? new SpannedString(text, true) : text == null ? null : text.toString());
    }

    public static String getEllipsisString(TruncateAt where) { return where == TruncateAt.END_SMALL ? "\u2025" : DOTS; }
    public static boolean isEmpty(CharSequence text) { return text == null || text.length() == 0; }
    public static String nullIfEmpty(String text) { return isEmpty(text) ? null : text; }
    public static String emptyIfNull(String text) { return text == null ? "" : text; }
    public static String firstNotEmpty(String a, String b) { return isEmpty(a) ? b : a; }
    public static int length(String text) { return text == null ? 0 : text.length(); }
    public static String safeIntern(String text) { return text == null ? null : text.intern(); }

    public static boolean equals(CharSequence a, CharSequence b) {
        if (a == b) return true;
        if (a == null || b == null || a.length() != b.length()) return false;
        if (a instanceof String && b instanceof String) return a.equals(b);
        for (int i = 0, n = a.length(); i < n; i++) if (a.charAt(i) != b.charAt(i)) return false;
        return true;
    }

    public static void getChars(CharSequence text, int start, int end, char[] out, int at) {
        if (text instanceof String) ((String) text).getChars(start, end, out, at);
        else if (text instanceof GetChars) ((GetChars) text).getChars(start, end, out, at);
        else if (text instanceof StringBuilder) ((StringBuilder) text).getChars(start, end, out, at);
        else if (text instanceof StringBuffer) ((StringBuffer) text).getChars(start, end, out, at);
        else for (int i = start; i < end; i++) out[at++] = text.charAt(i);
    }

    public static String substring(CharSequence text, int start, int end) {
        if (text instanceof String) return ((String) text).substring(start, end);
        if (text instanceof SpannableStringInternal) return text.toString().substring(start, end);
        if (text instanceof SpannableStringBuilder) return ((SpannableStringBuilder) text).substring(start, end);
        if (text instanceof StringBuilder) return ((StringBuilder) text).substring(start, end);
        char[] out = new char[end - start];
        getChars(text, start, end, out, 0);
        return new String(out);
    }

    public static int indexOf(CharSequence text, char c) { return indexOf(text, c, 0); }
    public static int indexOf(CharSequence text, char c, int start) { return indexOf(text, c, start, text.length()); }

    public static int indexOf(CharSequence text, char c, int start, int end) {
        int at = text instanceof String ? ((String) text).indexOf(c, start) : text.toString().indexOf(c, start);
        return at < end ? at : -1;
    }

    public static int lastIndexOf(CharSequence text, char c) { return lastIndexOf(text, c, text.length() - 1); }
    public static int lastIndexOf(CharSequence text, char c, int last) { return lastIndexOf(text, c, 0, last); }

    public static int lastIndexOf(CharSequence text, char c, int start, int last) {
        if (last < 0) return -1;
        int at = text.toString().lastIndexOf(c, Math.min(last, text.length() - 1));
        return at >= start ? at : -1;
    }

    public static int indexOf(CharSequence text, CharSequence what) { return indexOf(text, what, 0, text.length()); }
    public static int indexOf(CharSequence text, CharSequence what, int start) { return indexOf(text, what, start, text.length()); }

    public static int indexOf(CharSequence text, CharSequence what, int start, int end) {
        int at = text.toString().indexOf(what.toString(), start);
        return at >= 0 && at + what.length() <= end ? at : -1;
    }

    public static boolean regionMatches(CharSequence a, int from, CharSequence b, int other, int count) {
        if (from < 0 || other < 0 || count < 0 || from + count > a.length() || other + count > b.length()) return false;
        for (int i = 0; i < count; i++) if (a.charAt(from + i) != b.charAt(other + i)) return false;
        return true;
    }

    public static String join(CharSequence between, Object[] parts) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parts.length; i++) (i > 0 ? out.append(between) : out).append(parts[i]);
        return out.toString();
    }

    public static String join(CharSequence between, Iterable parts) {
        StringBuilder out = new StringBuilder();
        boolean first = true;
        for (Object one : parts) {
            if (!first) out.append(between);
            first = false;
            out.append(one);
        }
        return out.toString();
    }

    public static String[] split(String text, String expression) { return text.length() == 0 ? new String[0] : text.split(expression, -1); }
    public static String[] split(String text, Pattern pattern) { return text.length() == 0 ? new String[0] : pattern.split(text, -1); }

    public static CharSequence stringOrSpannedString(CharSequence text) {
        if (text == null || text instanceof SpannedString) return text;
        return text instanceof Spanned ? new SpannedString(text) : text.toString();
    }

    public static int getTrimmedLength(CharSequence text) {
        int start = 0, end = text.length();
        while (start < end && text.charAt(start) <= ' ') start++;
        while (end > start && text.charAt(end - 1) <= ' ') end--;
        return end - start;
    }

    public static CharSequence getReverse(CharSequence text, int start, int end) { return new StringBuilder(substring(text, start, end)).reverse().toString(); }

    public static void dumpSpans(CharSequence text, android.util.Printer out, String prefix) {
        if (!(text instanceof Spanned)) {
            out.println(prefix + text + ": (no spans)");
            return;
        }
        Spanned all = (Spanned) text;
        for (Object one : all.getSpans(0, all.length(), Object.class)) {
            int start = all.getSpanStart(one), end = all.getSpanEnd(one);
            out.println(prefix + all.subSequence(start, end) + ": " + Integer.toHexString(System.identityHashCode(one)) + " " + one.getClass().getName()
                + " (" + start + "-" + end + ") fl=#" + all.getSpanFlags(one));
        }
    }

    public static CharSequence replace(CharSequence template, String[] sources, CharSequence[] destinations) {
        SpannableStringBuilder out = new SpannableStringBuilder(template);
        for (String one : sources) {
            int at = indexOf(out, one);
            if (at >= 0) out.setSpan(one, at, at + one.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        for (int i = 0; i < sources.length; i++) {
            int start = out.getSpanStart(sources[i]), end = out.getSpanEnd(sources[i]);
            out.removeSpan(sources[i]);
            if (start >= 0) out.replace(start, end, destinations[i]);
        }
        return out;
    }

    public static CharSequence expandTemplate(CharSequence template, CharSequence... values) {
        if (values.length > 9) throw new IllegalArgumentException("max of 9 values are supported");
        SpannableStringBuilder out = new SpannableStringBuilder(template);
        for (int i = 0; i < out.length(); ) {
            char next = out.charAt(i) == '^' && i + 1 < out.length() ? out.charAt(i + 1) : 0;
            if (next == '^') {
                out.delete(i + 1, i + 2);
                i++;
            } else if (Character.isDigit(next)) {
                int which = Character.getNumericValue(next) - 1;
                if (which < 0) throw new IllegalArgumentException("template requests value ^" + (which + 1));
                if (which >= values.length) throw new IllegalArgumentException("template requests value ^" + (which + 1) + "; only " + values.length + " provided");
                out.replace(i, i + 2, values[which]);
                i += values[which].length();
            } else {
                i++;
            }
        }
        return out;
    }

    public static int getOffsetBefore(CharSequence text, int offset) {
        if (offset <= 0) return 0;
        int out = Clusters.before(text, offset);
        if (text instanceof Spanned) {
            Spanned spanned = (Spanned) text;
            for (ReplacementSpan one : spanned.getSpans(out, out, ReplacementSpan.class)) {
                int start = spanned.getSpanStart(one), end = spanned.getSpanEnd(one);
                if (start < out && end > out) out = start;
            }
        }
        return out;
    }

    public static int getOffsetAfter(CharSequence text, int offset) {
        if (offset >= text.length()) return text.length();
        int out = Clusters.after(text, offset);
        if (text instanceof Spanned) {
            Spanned spanned = (Spanned) text;
            for (ReplacementSpan one : spanned.getSpans(out, out, ReplacementSpan.class)) {
                int start = spanned.getSpanStart(one), end = spanned.getSpanEnd(one);
                if (start < out && end > out) out = end;
            }
        }
        return out;
    }

    public static void copySpansFrom(Spanned source, int start, int end, Class kind, Spannable dest, int at) {
        for (Object one : source.getSpans(start, end, kind == null ? Object.class : (Class<Object>) kind)) {
            int a = Math.max(start, source.getSpanStart(one)), b = Math.min(end, source.getSpanEnd(one));
            dest.setSpan(one, a - start + at, b - start + at, source.getSpanFlags(one));
        }
    }

    public static CharSequence toUpperCase(Locale locale, CharSequence source, boolean copySpans) {
        String text = source.toString(), upper = text.toUpperCase(locale == null ? Locale.getDefault() : locale);
        if (upper.equals(text)) return source;
        if (!copySpans || !(source instanceof Spanned)) return upper;
        Spanned from = (Spanned) source;
        SpannableStringBuilder out = new SpannableStringBuilder(upper);
        boolean same = upper.length() == text.length();
        for (Object one : from.getSpans(0, text.length(), Object.class)) {
            int a = from.getSpanStart(one), b = from.getSpanEnd(one);
            // Some letters become two, such as the German sharp s.
            if (!same) {
                a = text.substring(0, a).toUpperCase(locale).length();
                b = text.substring(0, b).toUpperCase(locale).length();
            }
            out.setSpan(one, Math.min(a, upper.length()), Math.min(b, upper.length()), from.getSpanFlags(one));
        }
        return out;
    }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, float avail, TruncateAt where) { return ellipsize(text, paint, avail, where, false, null); }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, float avail, TruncateAt where, boolean preserveLength, EllipsizeCallback callback) {
        return ellipsize(text, paint, avail, where, preserveLength, callback, TextDirectionHeuristics.FIRSTSTRONG_LTR, getEllipsisString(where));
    }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, float avail, TruncateAt where, boolean preserveLength,
            EllipsizeCallback callback, TextDirectionHeuristic way, String dots) {
        int length = text.length();
        Runs runs = new Runs(text, paint);
        if (runs.width(0, length, 0) <= avail) {
            if (callback != null) callback.ellipsized(0, 0);
            return text;
        }
        float room = avail - paint.measureText(dots);
        int left = 0, right = length;
        if (room < 0) {
            right = length;
        } else if (where == TruncateAt.START) {
            right = runs.firstThatFits(0, length, room);
        } else if (where == TruncateAt.END || where == TruncateAt.END_SMALL) {
            left = runs.lastThatFits(0, length, room);
        } else {
            right = runs.firstThatFits(0, length, room / 2);
            left = runs.lastThatFits(0, right, room - runs.width(right, length, 0));
        }
        if (callback != null) callback.ellipsized(left, right);
        if (preserveLength) {
            char[] letters = new char[length];
            getChars(text, 0, length, letters, 0);
            for (int i = left; i < right; i++) letters[i] = i - left < dots.length() ? dots.charAt(i - left) : '\ufeff';
            String out = new String(letters);
            if (!(text instanceof Spanned)) return out;
            SpannableString styled = new SpannableString(out);
            copySpansFrom((Spanned) text, 0, length, Object.class, styled, 0);
            return styled;
        }
        if (right - left == length) return "";
        if (!(text instanceof Spanned)) return substring(text, 0, left) + dots + substring(text, right, length);
        SpannableStringBuilder out = new SpannableStringBuilder();
        return out.append(text, 0, left).append(dots).append(text, right, length);
    }

    @Deprecated
    public static CharSequence commaEllipsize(CharSequence text, TextPaint paint, float avail, String oneMore, String more) {
        return commaEllipsize(text, paint, avail, oneMore, more, TextDirectionHeuristics.FIRSTSTRONG_LTR);
    }

    @Deprecated
    public static CharSequence commaEllipsize(CharSequence text, TextPaint paint, float avail, String oneMore, String more, TextDirectionHeuristic way) {
        Runs runs = new Runs(text, paint);
        int length = text.length(), commas = 0;
        if (runs.width(0, length, 0) <= avail) return text;
        for (int i = 0; i < length; i++) if (text.charAt(i) == ',') commas++;
        int rest = commas + 1, ok = 0;
        String after = "";
        for (int i = 0; i < length; i++) {
            if (text.charAt(i) != ',') continue;
            String tail = --rest == 1 ? " " + oneMore : " " + String.format(more, rest);
            if (runs.width(0, i + 1, 0) + paint.measureText(tail) > avail) break;
            ok = i + 1;
            after = tail;
        }
        return new SpannableStringBuilder(after).insert(0, text, 0, ok);
    }

    public static CharSequence listEllipsize(android.content.Context context, List<CharSequence> items, String separator, TextPaint paint, float avail, int more) {
        if (items == null || items.isEmpty()) return "";
        SpannableStringBuilder out = new SpannableStringBuilder();
        for (int n = items.size(); n > 0; n--) {
            out = new SpannableStringBuilder();
            for (int i = 0; i < n; i++) out.append(i > 0 ? separator : "").append(items.get(i));
            int rest = items.size() - n;
            if (rest > 0) out.append(context == null ? DOTS : context.getResources().getQuantityString(more, rest, rest));
            if (new Runs(out, paint).width(0, out.length(), 0) <= avail) return out;
        }
        return out;
    }

    public static String htmlEncode(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '<': out.append("&lt;"); break;
                case '>': out.append("&gt;"); break;
                case '&': out.append("&amp;"); break;
                case '\'': out.append("&#39;"); break;
                case '"': out.append("&quot;"); break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    public static CharSequence concat(CharSequence... parts) {
        if (parts.length == 0) return "";
        if (parts.length == 1) return parts[0];
        boolean spanned = false;
        for (CharSequence one : parts) spanned |= one instanceof Spanned;
        if (!spanned) {
            StringBuilder out = new StringBuilder();
            for (CharSequence one : parts) out.append(one);
            return out.toString();
        }
        SpannableStringBuilder out = new SpannableStringBuilder();
        for (CharSequence one : parts) out.append(one == null ? "null" : one);
        return new SpannedString(out);
    }

    public static boolean isGraphic(CharSequence text) {
        for (int i = 0; i < text.length(); i++) if (isGraphic(text.charAt(i))) return true;
        return false;
    }

    @Deprecated
    public static boolean isGraphic(char c) { return !Character.isISOControl(c) && !Character.isSpaceChar(c) && !Character.isSurrogate(c); }

    public static boolean isDigitsOnly(CharSequence text) {
        for (int i = 0; i < text.length(); i++) if (!Character.isDigit(text.charAt(i))) return false;
        return true;
    }

    public static boolean isPrintableAscii(char c) { return c >= ' ' && c <= '~' || c == '\r' || c == '\n'; }

    public static boolean isPrintableAsciiOnly(CharSequence text) {
        for (int i = 0; i < text.length(); i++) if (!isPrintableAscii(text.charAt(i))) return false;
        return true;
    }

    /** Which of the wanted reasons there are to write the next letter as a capital. */
    public static int getCapsMode(CharSequence text, int offset, int wanted) {
        if (offset < 0) return 0;
        int out = wanted & CAP_MODE_CHARACTERS;
        if ((wanted & (CAP_MODE_WORDS | CAP_MODE_SENTENCES)) == 0) return out;
        int i = offset;
        while (i > 0 && "\"'([{\u00ab\u2018\u201c\u00bf\u00a1".indexOf(text.charAt(i - 1)) >= 0) i--;
        int j = i;
        while (j > 0 && (text.charAt(j - 1) == ' ' || text.charAt(j - 1) == '\t')) j--;
        if (j == 0 || text.charAt(j - 1) == '\n') return out | wanted & (CAP_MODE_WORDS | CAP_MODE_SENTENCES);
        if (i == j) return out;
        out |= wanted & CAP_MODE_WORDS;
        if ((wanted & CAP_MODE_SENTENCES) == 0) return out;
        while (j > 0 && "\"')]}\u00bb\u2019\u201d".indexOf(text.charAt(j - 1)) >= 0) j--;
        if (j == 0) return out;
        char end = text.charAt(j - 1);
        if (end != '.' && end != '?' && end != '!') return out;
        // A dot after a word that has a dot itself is a short form, such as "e.g.".
        if (end == '.') {
            for (int k = j - 2; k >= 0 && text.charAt(k) != ' '; k--) {
                if (text.charAt(k) == '.') return out;
                if (!Character.isLetter(text.charAt(k))) break;
            }
        }
        return out | CAP_MODE_SENTENCES;
    }

    public static boolean delimitedStringContains(String text, char border, String item) {
        if (isEmpty(text) || isEmpty(item)) return false;
        return (border + text + border).contains(border + item + border);
    }

    @SuppressWarnings("unchecked")
    static <T> T[] removeEmptySpans(T[] spans, Spanned text, Class<T> type) {
        int n = 0;
        for (T one : spans) if (text.getSpanStart(one) != text.getSpanEnd(one)) n++;
        if (n == spans.length) return spans;
        T[] out = (T[]) java.lang.reflect.Array.newInstance(type, n);
        n = 0;
        for (T one : spans) if (text.getSpanStart(one) != text.getSpanEnd(one)) out[n++] = one;
        return out;
    }

    public static long packRangeInLong(int start, int end) { return (long) start << 32 | end & 0xffffffffL; }
    public static int unpackRangeStartFromLong(long range) { return (int) (range >>> 32); }
    public static int unpackRangeEndFromLong(long range) { return (int) range; }

    /** `View.LAYOUT_DIRECTION_RTL` (1) or `LAYOUT_DIRECTION_LTR` (0). */
    public static int getLayoutDirectionFromLocale(Locale locale) {
        if (locale == null) return 0;
        switch (locale.getLanguage()) {
            case "ar": case "fa": case "he": case "iw": case "ur": case "yi": case "ji": case "ps": case "sd": case "ug": case "dv": case "ckb": return 1;
            default: return 0;
        }
    }

    public static String formatSimple(String format, Object... arguments) { return String.format(Locale.US, format, arguments); }
    public static boolean hasStyleSpan(Spanned text) { return text.getSpans(0, text.length(), CharacterStyle.class).length > 0; }
    public static CharSequence trimNoCopySpans(CharSequence text) { return text instanceof Spanned ? new SpannableStringBuilder(text) : text; }

    public static void wrap(StringBuilder text, String start, String end) {
        text.insert(0, start);
        text.append(end);
    }

    public static <T extends CharSequence> T trimToParcelableSize(T text) { return trimToSize(text, 100000); }

    @SuppressWarnings("unchecked")
    public static <T extends CharSequence> T trimToSize(T text, int size) {
        if (size <= 0) throw new IllegalArgumentException();
        if (isEmpty(text) || text.length() <= size) return text;
        if (Character.isHighSurrogate(text.charAt(size - 1)) && Character.isLowSurrogate(text.charAt(size))) size--;
        return (T) text.subSequence(0, size);
    }

    @SuppressWarnings("unchecked")
    public static <T extends CharSequence> T trimToLengthWithEllipsis(T text, int size) {
        T out = trimToSize(text, size);
        return text == null || out.length() == text.length() ? out : (T) (out.toString() + "...");
    }

    static boolean isNewline(int point) { return point == '\n' || point == 0x2028 || point == 0x2029; }
    static boolean isWhitespace(int point) { return Character.isWhitespace(point) || point == 0xa0; }
    static boolean isWhitespaceExceptNewline(int point) { return isWhitespace(point) && !isNewline(point); }

    static boolean isPunctuation(int point) {
        return point < 0x80 ? point > ' ' && point != 0x7f && !Character.isLetterOrDigit(point) && "$+<=>^`|~".indexOf(point) < 0
            : Character.getType(point) == Character.OTHER_PUNCTUATION;
    }

    public static String withoutPrefix(String prefix, String text) { return prefix == null || text == null || !text.startsWith(prefix) ? text : text.substring(prefix.length()); }

    public static CharSequence makeSafeForPresentation(String unclean, int maxChars, float ellipsizeDip, int flags) {
        boolean trim = (flags & SAFE_STRING_FLAG_TRIM) != 0, single = (flags & SAFE_STRING_FLAG_SINGLE_LINE) != 0, first = (flags & SAFE_STRING_FLAG_FIRST_LINE) != 0;
        if (single && first) throw new IllegalArgumentException("Cannot set SAFE_STRING_FLAG_SINGLE_LINE and SAFE_STRING_FLAG_FIRST_LINE at the same time");
        String text = Html.fromHtml(maxChars > 0 && unclean.length() > maxChars ? unclean.substring(0, maxChars) : unclean).toString();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isNewline(c)) {
                if (first) break;
                if (!single) out.append('\n');
            } else if (!Character.isISOControl(c)) {
                out.append(c);
            }
        }
        String clean = trim ? out.toString().trim() : out.toString();
        if (ellipsizeDip <= 0) return clean;
        TextPaint paint = new TextPaint();
        paint.setTextSize(42);
        return ellipsize(clean, paint, ellipsizeDip, TruncateAt.END);
    }
}
