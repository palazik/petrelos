// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** The machine's search for patterns. A pattern is a `Peer`. */
public final class Pattern {
    /** `search` looks for the pattern anywhere, for a match of all the text, or for one at the start. */
    public static final int FIND = 0, WHOLE = 1, START = 2;

    private Pattern() {}

    public static native Peer compile(String pattern, int flags);
    public static native int groups(Peer pattern);
    public static native int group(Peer pattern, String name);
    /** Writes the start and the end of each group into `out`. */
    public static native boolean search(Peer pattern, String text, int from, int start, int end, int mode, int[] out);
}
