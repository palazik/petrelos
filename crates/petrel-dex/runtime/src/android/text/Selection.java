// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** The cursor and what is chosen in a text, kept as two marks on it. */
public class Selection {
    public static final class START implements NoCopySpan {
        private START() {}
    }

    public static final class END implements NoCopySpan {
        private END() {}
    }

    /** Where the cursor would like to be when it moves through shorter lines. */
    private static final class Memory implements NoCopySpan {
        private Memory() {}
    }

    public interface PositionIterator {
        int DONE = -1;

        int preceding(int position);
        int following(int position);
    }

    public static final Object SELECTION_START = new START(), SELECTION_END = new END();
    private static final Object MEMORY = new Memory();

    private Selection() {}

    public static final int getSelectionStart(CharSequence text) { return text instanceof Spanned ? ((Spanned) text).getSpanStart(SELECTION_START) : -1; }
    public static final int getSelectionEnd(CharSequence text) { return text instanceof Spanned ? ((Spanned) text).getSpanStart(SELECTION_END) : -1; }
    public static void setSelection(Spannable text, int start, int stop) { set(text, start, stop, -1); }

    private static void set(Spannable text, int start, int stop, int memory) {
        int a = getSelectionStart(text), b = getSelectionEnd(text);
        if (a != start || b != stop) {
            text.setSpan(SELECTION_START, start, start, Spanned.SPAN_POINT_POINT | Spanned.SPAN_INTERMEDIATE);
            text.setSpan(SELECTION_END, stop, stop, Spanned.SPAN_POINT_POINT);
        }
        if (memory != -1) text.setSpan(MEMORY, memory, memory, Spanned.SPAN_POINT_POINT);
        else if (text.getSpanStart(MEMORY) >= 0) text.removeSpan(MEMORY);
    }

    public static final void setSelection(Spannable text, int index) { setSelection(text, index, index); }
    public static final void selectAll(Spannable text) { setSelection(text, 0, text.length()); }
    public static final void extendSelection(Spannable text, int index) { extend(text, index, -1); }

    private static void extend(Spannable text, int index, int memory) {
        if (text.getSpanStart(SELECTION_END) != index || memory != -1) set(text, getSelectionStart(text), index, memory);
    }

    public static final void removeSelection(Spannable text) {
        text.removeSpan(SELECTION_START, Spanned.SPAN_INTERMEDIATE);
        text.removeSpan(SELECTION_END);
        text.removeSpan(MEMORY);
    }

    /** One line up or down, as near to the old column as it goes. */
    private static boolean vertical(Spannable text, Layout layout, int way, boolean extend) {
        int start = getSelectionStart(text), end = getSelectionEnd(text);
        if (!extend && start != end) {
            int to = way < 0 ? Math.min(start, end) : Math.max(start, end);
            setSelection(text, to);
            if (to == 0 && way < 0 || to == text.length() && way > 0) return false;
            return true;
        }
        int line = layout.getLineForOffset(end), to = line + way;
        if (to < 0 || to >= layout.getLineCount()) {
            if (extend) {
                extendSelection(text, way < 0 ? 0 : text.length());
                return true;
            }
            int edge = way < 0 ? 0 : text.length();
            if (end == edge) return false;
            setSelection(text, edge);
            return true;
        }
        int memory = text.getSpanStart(MEMORY);
        // The mark is the place in the text where the way up or down began.
        float x = layout.getPrimaryHorizontal(memory >= 0 ? memory : end);
        int kept = memory >= 0 ? memory : end, move = layout.getOffsetForHorizontal(to, x);
        if (extend) extend(text, move, kept);
        else set(text, move, move, kept);
        return true;
    }

    public static boolean moveUp(Spannable text, Layout layout) { return vertical(text, layout, -1, false); }
    public static boolean moveDown(Spannable text, Layout layout) { return vertical(text, layout, 1, false); }
    public static boolean extendUp(Spannable text, Layout layout) { return vertical(text, layout, -1, true); }
    public static boolean extendDown(Spannable text, Layout layout) { return vertical(text, layout, 1, true); }

    private static boolean horizontal(Spannable text, Layout layout, boolean left) {
        int start = getSelectionStart(text), end = getSelectionEnd(text);
        if (start != end) {
            setSelection(text, left ? Math.min(start, end) : Math.max(start, end));
            return true;
        }
        int to = left ? layout.getOffsetToLeftOf(end) : layout.getOffsetToRightOf(end);
        if (to == end) return false;
        setSelection(text, to);
        return true;
    }

    public static boolean moveLeft(Spannable text, Layout layout) { return horizontal(text, layout, true); }
    public static boolean moveRight(Spannable text, Layout layout) { return horizontal(text, layout, false); }

    public static boolean extendLeft(Spannable text, Layout layout) {
        int end = getSelectionEnd(text), to = layout.getOffsetToLeftOf(end);
        if (to != end) extendSelection(text, to);
        return true;
    }

    public static boolean extendRight(Spannable text, Layout layout) {
        int end = getSelectionEnd(text), to = layout.getOffsetToRightOf(end);
        if (to != end) extendSelection(text, to);
        return true;
    }

    private static int edge(Spannable text, Layout layout, boolean left) {
        int line = layout.getLineForOffset(getSelectionEnd(text)), start = layout.getLineStart(line);
        if (left == (layout.getParagraphDirection(line) == Layout.DIR_LEFT_TO_RIGHT)) return start;
        int end = layout.getLineEnd(line);
        return line == layout.getLineCount() - 1 || end == start ? end : TextUtils.getOffsetBefore(text, end);
    }

    public static boolean extendToLeftEdge(Spannable text, Layout layout) { extendSelection(text, edge(text, layout, true)); return true; }
    public static boolean extendToRightEdge(Spannable text, Layout layout) { extendSelection(text, edge(text, layout, false)); return true; }

    private static boolean jump(Spannable text, int to) {
        boolean moves = getSelectionStart(text) != to || getSelectionEnd(text) != to;
        setSelection(text, to);
        return moves;
    }

    public static boolean moveToLeftEdge(Spannable text, Layout layout) { return jump(text, edge(text, layout, true)); }
    public static boolean moveToRightEdge(Spannable text, Layout layout) { return jump(text, edge(text, layout, false)); }

    private static int paragraph(Spannable text, boolean start) {
        int at = Math.max(0, getSelectionEnd(text));
        if (start) {
            int found = at < 2 ? -1 : TextUtils.lastIndexOf(text, '\n', at - 2);
            return found + 1;
        }
        int found = TextUtils.indexOf(text, '\n', Math.min(text.length(), at + 1));
        return found < 0 ? text.length() : found;
    }

    public static boolean moveToParagraphStart(Spannable text, Layout layout) { return jump(text, paragraph(text, true)); }
    public static boolean moveToParagraphEnd(Spannable text, Layout layout) { return jump(text, paragraph(text, false)); }
    public static boolean extendToParagraphStart(Spannable text) { extendSelection(text, paragraph(text, true)); return true; }
    public static boolean extendToParagraphEnd(Spannable text) { extendSelection(text, paragraph(text, false)); return true; }

    public static boolean moveToPreceding(Spannable text, PositionIterator words, boolean extend) { return word(text, words.preceding(getSelectionEnd(text)), extend); }
    public static boolean moveToFollowing(Spannable text, PositionIterator words, boolean extend) { return word(text, words.following(getSelectionEnd(text)), extend); }

    private static boolean word(Spannable text, int to, boolean extend) {
        if (to != PositionIterator.DONE) {
            if (extend) extendSelection(text, to);
            else setSelection(text, to);
        }
        return true;
    }
}
