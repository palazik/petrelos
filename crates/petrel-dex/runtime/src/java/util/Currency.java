// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import petrel.World;

/** The money of ISO 4217. */
public final class Currency implements java.io.Serializable {
    private static final HashMap<String, Currency> given = new HashMap<>();
    private final String code;
    private Currency(String code) { this.code = code; }

    public static synchronized Currency getInstance(String code) {
        if (!World.money.containsKey(code)) throw new IllegalArgumentException("The input currency code: \"" + code + "\" " + (code.length() == 3 ? "is not a valid ISO 4217 code" : "must have a length of 3 characters"));
        return given.computeIfAbsent(code, Currency::new);
    }

    public static Currency getInstance(Locale locale) {
        String money = World.part(World.lands, locale.getCountry(), 1);
        if (money == null) throw new IllegalArgumentException("The country of the input locale: \"" + locale + "\" is not a valid ISO 3166 country code");
        return money.equals("---") ? null : getInstance(money);
    }

    public static Set<Currency> getAvailableCurrencies() {
        Set<Currency> all = new HashSet<>();
        for (String code : World.money.keySet()) all.add(getInstance(code));
        return all;
    }

    public String getCurrencyCode() { return code; }
    public String getSymbol() { return getSymbol(Locale.getDefault(Locale.Category.DISPLAY)); }
    public String getSymbol(Locale locale) { return World.sign(code, locale); }
    public int getDefaultFractionDigits() { return Integer.parseInt(World.part(World.money, code, 1)); }
    public int getNumericCode() { return Integer.parseInt(getNumericCodeAsString()); }
    public String getNumericCodeAsString() { return World.part(World.money, code, 0); }
    public String getDisplayName() { return World.part(World.money, code, 2); }
    public String getDisplayName(Locale locale) { Objects.requireNonNull(locale); return getDisplayName(); }
    public String toString() { return code; }
}
