// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import java.util.Iterator;

/** Walks through two cursors that are ordered by the same columns. */
public final class CursorJoiner implements Iterator<CursorJoiner.Result>, Iterable<CursorJoiner.Result> {
    public enum Result {RIGHT, LEFT, BOTH}

    private final Cursor left, right;
    private final int[] leftColumns, rightColumns;
    private Result last;

    public CursorJoiner(Cursor left, String[] leftNames, Cursor right, String[] rightNames) {
        if (leftNames.length != rightNames.length) throw new IllegalArgumentException("you must have the same number of columns on the left and right, " + leftNames.length + " != " + rightNames.length);
        this.left = left;
        this.right = right;
        left.moveToFirst();
        right.moveToFirst();
        leftColumns = columns(left, leftNames);
        rightColumns = columns(right, rightNames);
    }

    private static int[] columns(Cursor cursor, String[] names) {
        int[] out = new int[names.length];
        for (int i = 0; i < out.length; i++) out[i] = cursor.getColumnIndexOrThrow(names[i]);
        return out;
    }

    public Iterator<Result> iterator() { return this; }

    private void step() {
        if (last == Result.LEFT || last == Result.BOTH) left.moveToNext();
        if (last == Result.RIGHT || last == Result.BOTH) right.moveToNext();
        last = null;
    }

    public boolean hasNext() {
        step();
        return !left.isAfterLast() || !right.isAfterLast();
    }

    public Result next() {
        if (!hasNext()) throw new IllegalStateException("you must only call next() when hasNext() is true");
        if (left.isAfterLast()) return last = Result.RIGHT;
        if (right.isAfterLast()) return last = Result.LEFT;
        for (int i = 0; i < leftColumns.length; i++) {
            String a = left.getString(leftColumns[i]), b = right.getString(rightColumns[i]);
            int order = a == null ? b == null ? 0 : -1 : b == null ? 1 : a.compareTo(b);
            if (order != 0) return last = order < 0 ? Result.LEFT : Result.RIGHT;
        }
        return last = Result.BOTH;
    }

    public void remove() { throw new UnsupportedOperationException("not implemented"); }
}
