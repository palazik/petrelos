// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** What a view is at the moment, and what something asks for: a number below zero must not be there. */
public class StateSet {
    public static final int[] WILD_CARD = new int[0];
    public static final int[] NOTHING = new int[] {0};

    private StateSet() {}

    public static boolean isWildCard(int[] wanted) { return wanted.length == 0 || wanted[0] == 0; }

    public static boolean stateSetMatches(int[] wanted, int[] states) {
        if (states == null) return wanted == null || isWildCard(wanted);
        for (int one : wanted) {
            if (one == 0) break;
            boolean found = false;
            for (int state : states) {
                if (state == 0) break;
                if (state == Math.abs(one)) found = true;
            }
            if (found != one > 0) return false;
        }
        return true;
    }

    public static boolean stateSetMatches(int[] wanted, int state) { return stateSetMatches(wanted, new int[] {state}); }

    public static int[] trimStateSet(int[] states, int size) {
        return states.length == size ? states : java.util.Arrays.copyOf(states, size);
    }
}
