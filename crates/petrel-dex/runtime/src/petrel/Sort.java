// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Sorts arrays of numbers. */
public final class Sort {
    /** `floating` is 1 for single numbers with a point, and 0 for all others: their kind is known. */
    private static native void sort(Object items, int start, int end, boolean floating);
    public static void sort(float[] items, int start, int end) { sort(items, start, end, true); }
    public static void sort(double[] items, int start, int end) { sort(items, start, end, true); }
    public static void sort(Object items, int start, int end) { sort(items, start, end, false); }
}
