// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** Not for apps: where a cursor may stand, so that it does not get between the parts of one sign. */
public final class Clusters {
    private Clusters() {}

    private static boolean joins(int point) {
        if (point < 0x300) return false;
        return point < 0x370 || point == 0x200d || point == 0x20e3 || point >= 0xfe00 && point <= 0xfe0f || point >= 0x1f3fb && point <= 0x1f3ff
            || point >= 0x483 && point <= 0x489 || point >= 0x591 && point <= 0x5bd || point >= 0x610 && point <= 0x61a || point >= 0x64b && point <= 0x65f
            || point >= 0x20d0 && point <= 0x20ff || point >= 0x1ab0 && point <= 0x1aff || point >= 0xe0020 && point <= 0xe007f
            || point >= 0x900 && point < 0xe00 && Character.getType(point) == Character.NON_SPACING_MARK;
    }

    private static boolean flag(int point) { return point >= 0x1f1e6 && point <= 0x1f1ff; }

    /** Whether one sign ends and another one begins at a place. */
    public static boolean borders(CharSequence text, int at) {
        int length = text.length();
        if (at <= 0 || at >= length) return at == 0 || at == length;
        char after = text.charAt(at), before = text.charAt(at - 1);
        if (after < 0x300) return after != '\n' || before != '\r';
        if (Character.isLowSurrogate(after) && Character.isHighSurrogate(before)) return false;
        int next = Character.codePointAt(text, at);
        if (joins(next)) return before == '\n';
        if (before == 0x200d) return next < 0x2000;
        if (flag(next)) {
            int flags = 0;
            for (int i = at; i >= 2 && flag(Character.codePointBefore(text, i)); i -= 2) flags++;
            return flags % 2 == 0;
        }
        return true;
    }

    public static int after(CharSequence text, int at) {
        int length = text.length();
        if (at >= length) return length;
        do at++;
        while (at < length && !borders(text, at));
        return at;
    }

    public static int before(CharSequence text, int at) {
        if (at <= 0) return 0;
        do at--;
        while (at > 0 && !borders(text, at));
        return at;
    }
}
