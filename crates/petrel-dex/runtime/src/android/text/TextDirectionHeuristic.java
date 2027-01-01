// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public interface TextDirectionHeuristic {
    boolean isRtl(char[] text, int start, int count);
    boolean isRtl(CharSequence text, int start, int count);
}
