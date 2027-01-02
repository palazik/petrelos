// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public class KeyCharacterMap {
    public static final int BUILT_IN_KEYBOARD = 0, VIRTUAL_KEYBOARD = -1, NUMERIC = 1, PREDICTIVE = 2, ALPHA = 3, FULL = 4,
        SPECIAL_FUNCTION = 5, MODIFIER_BEHAVIOR_CHORDED = 0, MODIFIER_BEHAVIOR_CHORDED_OR_TOGGLED = 1,
        COMBINING_ACCENT = -2147483648, COMBINING_ACCENT_MASK = 2147483647;

    public static class UnavailableException extends RuntimeException {
        public UnavailableException(String text) { super(text); }
    }

    public static class KeyData {
        public static final int META_LENGTH = 4;
        public char displayLabel, number;
        public char[] meta = new char[META_LENGTH];
    }

    /** A letter with the sign that was typed before it, or 0. */
    public static int getDeadChar(int sign, int letter) {
        int mark = "`\u00b4^~\u00a8\u00af\u02d8\u02da\u00b8".indexOf(sign);
        if (mark < 0) return 0;
        String one = java.text.Normalizer.normalize("" + (char) letter + "\u0300\u0301\u0302\u0303\u0308\u0304\u0306\u030a\u0327".charAt(mark), java.text.Normalizer.Form.NFC);
        return one.length() == 1 ? one.charAt(0) : 0;
    }

    public static KeyCharacterMap load(int device) { return new KeyCharacterMap(); }
    public int get(int code, int meta) { return new KeyEvent(0, 0, 0, code, 0, meta).getUnicodeChar(); }
    public char getNumber(int code) { return new KeyEvent(0, code).getNumber(); }
    public char getDisplayLabel(int code) { return new KeyEvent(0, code).getDisplayLabel(); }
    public boolean isPrintingKey(int code) { return new KeyEvent(0, code).isPrintingKey(); }
    public int getKeyboardType() { return FULL; }
    public int getModifierBehavior() { return 0; }
    public static boolean deviceHasKey(int code) { return code == KeyEvent.KEYCODE_BACK; }
    public static boolean[] deviceHasKeys(int[] codes) { boolean[] out = new boolean[codes.length]; for (int i = 0; i < out.length; i++) out[i] = deviceHasKey(codes[i]); return out; }

    public KeyEvent[] getEvents(char[] chars) {
        KeyEvent[] out = new KeyEvent[2 * chars.length];
        for (int i = 0; i < chars.length; i++) {
            int code = KeyEvent.petrelCode(chars[i]);
            if (code == 0) return null;
            int meta = Character.isUpperCase(chars[i]) ? KeyEvent.META_SHIFT_ON : 0;
            out[2 * i] = new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, 0, meta);
            out[2 * i + 1] = new KeyEvent(0, 0, KeyEvent.ACTION_UP, code, 0, meta);
        }
        return out;
    }
}
