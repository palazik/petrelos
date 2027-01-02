// SPDX-License-Identifier: GPL-3.0-or-later
package android.icu.util;

import java.util.Locale;

/** A locale as the large library names it: with an underscore. */
public final class ULocale implements java.io.Serializable, Comparable<ULocale> {
    public static final ULocale ENGLISH = new ULocale("en"), FRENCH = new ULocale("fr"), GERMAN = new ULocale("de"), ITALIAN = new ULocale("it"), JAPANESE = new ULocale("ja"), KOREAN = new ULocale("ko"),
        CHINESE = new ULocale("zh"), FRANCE = new ULocale("fr_FR"), GERMANY = new ULocale("de_DE"), ITALY = new ULocale("it_IT"), JAPAN = new ULocale("ja_JP"), KOREA = new ULocale("ko_KR"),
        UK = new ULocale("en_GB"), US = new ULocale("en_US"), CANADA = new ULocale("en_CA"), CANADA_FRENCH = new ULocale("fr_CA"), ROOT = new ULocale("");

    public enum Category { DISPLAY, FORMAT }

    private final Locale own;

    private ULocale(Locale own) { this.own = own; }
    public ULocale(String name) { this(Locale.forLanguageTag(name.replace('_', '-'))); }
    public ULocale(String language, String country) { this(new Locale(language, country)); }
    public ULocale(String language, String country, String variant) { this(new Locale(language, country, variant)); }

    public static ULocale forLocale(Locale locale) { return locale == null ? null : new ULocale(locale); }
    public static ULocale forLanguageTag(String tag) { return new ULocale(Locale.forLanguageTag(tag)); }
    public static ULocale createCanonical(String name) { return new ULocale(name); }
    public static ULocale getDefault() { return new ULocale(Locale.getDefault()); }
    public static ULocale getDefault(Category category) { return getDefault(); }

    public static ULocale[] getAvailableLocales() {
        Locale[] all = Locale.getAvailableLocales();
        ULocale[] out = new ULocale[all.length];
        for (int i = 0; i < out.length; i++) out[i] = new ULocale(all[i]);
        return out;
    }

    /** With the script and the country that most people mean. */
    public static ULocale addLikelySubtags(ULocale of) { return of; }
    public static ULocale minimizeSubtags(ULocale of) { return of; }

    public Locale toLocale() { return own; }
    public String toLanguageTag() { return own.toLanguageTag(); }
    public String getLanguage() { return own.getLanguage(); }
    public String getScript() { return own.getScript(); }
    public String getCountry() { return own.getCountry(); }
    public String getVariant() { return own.getVariant(); }
    public String getBaseName() { return toString(); }
    public String getName() { return toString(); }
    public String getKeywordValue(String name) { return null; }
    public String getUnicodeLocaleType(String key) { return null; }
    public boolean isRightToLeft() { return android.text.TextUtils.getLayoutDirectionFromLocale(own) == 1; }
    public String getDisplayName() { return own.getDisplayName(); }
    public String getDisplayName(ULocale in) { return own.getDisplayName(in.own); }
    public String getDisplayLanguage() { return own.getDisplayLanguage(); }
    public String getDisplayLanguage(ULocale in) { return own.getDisplayLanguage(in.own); }
    public String getDisplayCountry() { return own.getDisplayCountry(); }
    public String getDisplayCountry(ULocale in) { return own.getDisplayCountry(in.own); }
    public int compareTo(ULocale other) { return toString().compareTo(other.toString()); }
    public boolean equals(Object other) { return other instanceof ULocale && own.equals(((ULocale) other).own); }
    public int hashCode() { return own.hashCode(); }

    public String toString() {
        StringBuilder out = new StringBuilder(getLanguage());
        for (String part : new String[] {getScript(), getCountry(), getVariant()}) {
            if (!part.isEmpty()) out.append('_').append(part);
        }
        return out.toString();
    }
}
