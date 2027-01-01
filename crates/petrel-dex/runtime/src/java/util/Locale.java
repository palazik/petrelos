// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class Locale implements Cloneable, java.io.Serializable {
    public static final Locale ENGLISH = new Locale("en");
    public static final Locale US = new Locale("en", "US");
    public static final Locale UK = new Locale("en", "GB");
    public static final Locale CANADA = new Locale("en", "CA");
    public static final Locale FRENCH = new Locale("fr");
    public static final Locale FRANCE = new Locale("fr", "FR");
    public static final Locale CANADA_FRENCH = new Locale("fr", "CA");
    public static final Locale GERMAN = new Locale("de");
    public static final Locale GERMANY = new Locale("de", "DE");
    public static final Locale ITALIAN = new Locale("it");
    public static final Locale ITALY = new Locale("it", "IT");
    public static final Locale JAPANESE = new Locale("ja");
    public static final Locale JAPAN = new Locale("ja", "JP");
    public static final Locale KOREAN = new Locale("ko");
    public static final Locale KOREA = new Locale("ko", "KR");
    public static final Locale CHINESE = new Locale("zh");
    public static final Locale CHINA = new Locale("zh", "CN");
    public static final Locale SIMPLIFIED_CHINESE = CHINA;
    public static final Locale TAIWAN = new Locale("zh", "TW");
    public static final Locale TRADITIONAL_CHINESE = TAIWAN;
    public static final Locale ROOT = new Locale("", "");

    public enum Category { DISPLAY, FORMAT }

    private static Locale chosen = US;

    private final String language, country, variant;

    public Locale(String language) {
        this(language, "", "");
    }

    public Locale(String language, String country) {
        this(language, country, "");
    }

    public Locale(String language, String country, String variant) {
        this.language = language.toLowerCase();
        this.country = country.toUpperCase();
        this.variant = variant;
    }

    public static Locale getDefault() { return chosen; }
    public static Locale getDefault(Category category) { return chosen; }
    public static void setDefault(Locale locale) { chosen = Objects.requireNonNull(locale); }
    public static void setDefault(Category category, Locale locale) { setDefault(locale); }
    public static Locale[] getAvailableLocales() { return new Locale[] {ENGLISH, US, UK}; }
    public static String[] getISOCountries() { return new String[] {"CA", "CN", "DE", "FR", "GB", "IT", "JP", "KR", "US"}; }
    public static String[] getISOLanguages() { return new String[] {"de", "en", "fr", "it", "ja", "ko", "zh"}; }

    public static Locale forLanguageTag(String tag) {
        String[] parts = tag.replace('_', '-').split("-");
        return new Locale(parts[0], parts.length > 1 && parts[1].length() < 4 ? parts[1] : "");
    }

    public String getLanguage() { return language; }
    public String getCountry() { return country; }
    public String getVariant() { return variant; }
    public String getScript() { return ""; }
    public String getISO3Language() { return language; }
    public String getISO3Country() { return country; }
    public String toLanguageTag() { return language.isEmpty() ? "und" : country.isEmpty() ? language : language + "-" + country; }
    public String getDisplayLanguage() { return language.equals("en") ? "English" : language; }
    public String getDisplayLanguage(Locale locale) { return getDisplayLanguage(); }
    public String getDisplayCountry() { return country.equals("US") ? "United States" : country; }
    public String getDisplayCountry(Locale locale) { return getDisplayCountry(); }
    public String getDisplayName(Locale locale) { return getDisplayName(); }
    public int hashCode() { return toString().hashCode(); }
    public boolean equals(Object other) { return other instanceof Locale && other.toString().equals(toString()); }
    public Object clone() { return this; }

    public String getDisplayName() {
        return country.isEmpty() ? getDisplayLanguage() : getDisplayLanguage() + " (" + getDisplayCountry() + ")";
    }

    public String toString() {
        String text = country.isEmpty() && variant.isEmpty() ? language : language + "_" + country;
        return variant.isEmpty() ? text : text + "_" + variant;
    }
}
