// SPDX-License-Identifier: GPL-3.0-or-later
package android.telephony;

public class PhoneNumberUtils {
    public static final char PAUSE = ',', WAIT = ';', WILD = 'N';
    public static boolean isISODigit(char c) { return c >= '0' && c <= '9'; }
    public static boolean is12Key(char c) { return isISODigit(c) || c == '*' || c == '#'; }
    public static boolean isDialable(char c) { return is12Key(c) || c == '+' || c == WILD; }
    public static boolean isReallyDialable(char c) { return is12Key(c) || c == '+'; }

    public static String stripSeparators(String number) {
        if (number == null) return null;
        StringBuilder out = new StringBuilder();
        for (char c : number.toCharArray()) if (isDialable(c) || c == PAUSE || c == WAIT) out.append(c);
        return out.toString();
    }

    public static String normalizeNumber(String number) {
        StringBuilder out = new StringBuilder();
        for (char c : (number == null ? "" : number).toCharArray()) if (Character.digit(c, 10) >= 0) out.append(Character.digit(c, 10)); else if (c == '+' && out.length() == 0) out.append(c);
        return out.toString();
    }

    public static boolean isGlobalPhoneNumber(String number) { return number != null && number.matches("[\\+]?[0-9.-]+"); }
    public static String formatNumber(String number) { return number; }
    public static String formatNumber(String number, String country) { return number; }

    public static boolean compare(String a, String b) {
        a = normalizeNumber(a);
        b = normalizeNumber(b);
        int n = Math.min(7, Math.min(a.length(), b.length()));
        return a.equals(b) || n >= 7 && a.substring(a.length() - 7).equals(b.substring(b.length() - 7));
    }
}
