// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public class Emoji {
    public static int COMBINING_ENCLOSING_KEYCAP = 0x20e3, ZERO_WIDTH_JOINER = 0x200d, VARIATION_SELECTOR_16 = 0xfe0f, CANCEL_TAG = 0xe007f;

    public static boolean isRegionalIndicatorSymbol(int point) { return point >= 0x1f1e6 && point <= 0x1f1ff; }
    public static boolean isEmojiModifier(int point) { return point >= 0x1f3fb && point <= 0x1f3ff; }
    public static boolean isEmojiModifierBase(int point) { return isEmoji(point) && !isEmojiModifier(point); }
    public static boolean isEmoji(int point) { return point >= 0x1f300 && point < 0x1fb00 || point >= 0x2600 && point < 0x27c0 || point >= 0x1f000 && point < 0x1f200; }
    public static boolean isKeycapBase(int point) { return point >= '0' && point <= '9' || point == '#' || point == '*'; }
    public static boolean isTagSpecChar(int point) { return point >= 0xe0020 && point <= 0xe007e; }
}
