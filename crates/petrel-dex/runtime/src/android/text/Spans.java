// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import java.lang.reflect.Array;
import java.util.Arrays;
import java.util.IdentityHashMap;

/** What is set on a text, in the order in which it was set. */
final class Spans {
    Object[] what = new Object[4];
    int[] from = new int[4], to = new int[4], flags = new int[4];
    int count;
    /** Grows with every change, so that a layout knows when to look again. */
    int edition;
    int spanWatchers, textWatchers;
    private IdentityHashMap<Object, Integer> places;
    private int searches;

    int find(Object tag) {
        if (places != null) {
            Integer at = places.get(tag);
            return at == null ? -1 : at;
        }
        for (int i = 0; i < count; i++) if (what[i] == tag) return i;
        return -1;
    }

    /** As `find`, for who will add many. */
    int findOften(Object tag) {
        if (places == null && count > 64 && ++searches > 32) {
            places = new IdentityHashMap<>();
            for (int i = 0; i < count; i++) places.put(what[i], i);
        }
        return find(tag);
    }

    void add(Object tag, int start, int end, int flag) {
        if (count == what.length) {
            int size = count * 2;
            what = Arrays.copyOf(what, size);
            from = Arrays.copyOf(from, size);
            to = Arrays.copyOf(to, size);
            flags = Arrays.copyOf(flags, size);
        }
        what[count] = tag;
        from[count] = start;
        to[count] = end;
        flags[count] = flag;
        if (places != null) places.put(tag, count);
        count++;
        edition++;
        if (tag instanceof SpanWatcher) spanWatchers++;
        if (tag instanceof TextWatcher) textWatchers++;
    }

    void remove(int i) {
        Object tag = what[i];
        int after = count - i - 1;
        System.arraycopy(what, i + 1, what, i, after);
        System.arraycopy(from, i + 1, from, i, after);
        System.arraycopy(to, i + 1, to, i, after);
        System.arraycopy(flags, i + 1, flags, i, after);
        what[--count] = null;
        places = null;
        searches = 0;
        edition++;
        if (tag instanceof SpanWatcher) spanWatchers--;
        if (tag instanceof TextWatcher) textWatchers--;
    }

    @SuppressWarnings("unchecked")
    <T> T[] get(int start, int end, Class<T> type) {
        if (type == null) type = (Class<T>) Object.class;
        int[] found = null;
        int n = 0;
        boolean sort = false;
        for (int i = 0; i < count; i++) {
            int a = from[i], b = to[i];
            if (a > end || b < start) continue;
            if (a != b && start != end && (a == end || b == start)) continue;
            if (type != Object.class && !type.isInstance(what[i])) continue;
            if (found == null) found = new int[count - i];
            found[n++] = i;
            if ((flags[i] & Spanned.SPAN_PRIORITY) != 0) sort = true;
        }
        T[] out = (T[]) Array.newInstance(type, n);
        if (sort) byPriority(found, n);
        for (int i = 0; i < n; i++) out[i] = (T) what[found[i]];
        return out;
    }

    private void byPriority(int[] list, int n) {
        for (int i = 1; i < n; i++) {
            int one = list[i], rank = flags[one] & Spanned.SPAN_PRIORITY, j = i;
            for (; j > 0 && (flags[list[j - 1]] & Spanned.SPAN_PRIORITY) < rank; j--) list[j] = list[j - 1];
            list[j] = one;
        }
    }

    int next(int start, int limit, Class<?> type) {
        boolean any = type == null || type == Object.class;
        for (int i = 0; i < count; i++) {
            int a = from[i], b = to[i];
            boolean first = a > start && a < limit, last = b > start && b < limit;
            if ((first || last) && (any || type.isInstance(what[i]))) limit = first ? a : b;
        }
        return limit;
    }

    /** Copies what lies on a part of another text, moved by `shift`. Whoever watches a text is not copied. */
    void copy(Spanned text, int start, int end, int shift, boolean watchers) {
        Object[] all = text.getSpans(start, end, Object.class);
        for (Object one : all) {
            if (!watchers && one instanceof NoCopySpan) continue;
            int a = Math.max(start, text.getSpanStart(one)), b = Math.min(end, text.getSpanEnd(one));
            add(one, a + shift, b + shift, text.getSpanFlags(one));
        }
    }

    static boolean same(Spanned a, Object other) {
        if (!(other instanceof Spanned) || !a.toString().equals(other.toString())) return false;
        Spanned b = (Spanned) other;
        Object[] mine = a.getSpans(0, a.length(), Object.class), yours = b.getSpans(0, b.length(), Object.class);
        if (mine.length != yours.length) return false;
        for (int i = 0; i < mine.length; i++) {
            Object one = mine[i], two = yours[i];
            if (one == a ? two != b : one == null || !one.equals(two)) return false;
            if (a.getSpanStart(one) != b.getSpanStart(two) || a.getSpanEnd(one) != b.getSpanEnd(two) || a.getSpanFlags(one) != b.getSpanFlags(two)) return false;
        }
        return true;
    }

    static void check(String what, int start, int end, int length) {
        if (end < start) throw new IndexOutOfBoundsException(what + " (" + start + " ... " + end + ") has end before start");
        if (start < 0) throw new IndexOutOfBoundsException(what + " (" + start + " ... " + end + ") starts before 0");
        if (end > length) throw new IndexOutOfBoundsException(what + " (" + start + " ... " + end + ") ends beyond length " + length);
    }
}
