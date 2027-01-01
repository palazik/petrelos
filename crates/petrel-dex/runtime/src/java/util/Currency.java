// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class Currency implements java.io.Serializable {
    private static final String[] KNOWN = {"USD", "$", "US Dollar", "EUR", "€", "Euro", "GBP", "£", "British Pound",
        "JPY", "¥", "Japanese Yen", "CHF", "CHF", "Swiss Franc", "CNY", "CN¥", "Chinese Yuan", "CAD", "CA$",
        "Canadian Dollar", "AUD", "A$", "Australian Dollar", "INR", "₹", "Indian Rupee", "KRW", "₩", "South Korean Won"};

    private final String code;

    private Currency(String code) {
        this.code = code;
    }

    public static Currency getInstance(String code) {
        if (code.length() != 3) throw new IllegalArgumentException("Unsupported ISO 4217 currency code: " + code);
        return new Currency(code);
    }

    public static Currency getInstance(Locale locale) {
        String country = locale.getCountry();
        if (country.equals("GB")) return new Currency("GBP");
        if (country.equals("JP")) return new Currency("JPY");
        return new Currency("DE FR IT".contains(country) && !country.isEmpty() ? "EUR" : "USD");
    }

    public static Set<Currency> getAvailableCurrencies() {
        Set<Currency> all = new LinkedHashSet<>();
        for (int i = 0; i < KNOWN.length; i += 3) all.add(new Currency(KNOWN[i]));
        return all;
    }

    private String known(int part) {
        for (int i = 0; i < KNOWN.length; i += 3) if (KNOWN[i].equals(code)) return KNOWN[i + part];
        return code;
    }

    public String getCurrencyCode() { return code; }
    public String getSymbol() { return known(1); }
    public String getSymbol(Locale locale) { return known(1); }
    public String getDisplayName() { return known(2); }
    public String getDisplayName(Locale locale) { return known(2); }
    public int getDefaultFractionDigits() { return code.equals("JPY") || code.equals("KRW") ? 0 : 2; }
    public String toString() { return code; }
    public int hashCode() { return code.hashCode(); }
    public boolean equals(Object other) { return other instanceof Currency && ((Currency) other).code.equals(code); }
}
