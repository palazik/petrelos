// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Locale.LanguageRange;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.Callable;

/** The codes and names of languages, countries and money, and choices among languages. */
public class Money implements Runnable {
    private static final StringBuilder out = new StringBuilder();

    private static void say(Object what) { out.append(what).append('\n'); }

    private static void step(String what, Callable<?> act) {
        try {
            say(what + ": " + act.call());
        } catch (Throwable e) {
            // Every machine has its own words for these three.
            say(what + ": " + (e instanceof NullPointerException || e instanceof ClassCastException && e.getMessage().startsWith("class") || e instanceof ClassCastException && e.getMessage().startsWith("java.lang") || e instanceof ArrayIndexOutOfBoundsException ? e.getClass() : e));
        }
    }

    public void run() {
        step("countries", () -> { StringBuilder s = new StringBuilder(); for (String code : Locale.getISOCountries()) s.append(code).append(new Locale("", code).getISO3Country()).append(new Locale("", code).getDisplayCountry(Locale.US)).append(' '); return s; });
        step("languages", () -> { StringBuilder s = new StringBuilder(); for (String code : Locale.getISOLanguages()) s.append(code).append(new Locale(code).getISO3Language()).append(new Locale(code).getDisplayLanguage(Locale.US)).append(' '); return s; });
        for (Locale.IsoCountryCode kind : Locale.IsoCountryCode.values()) step("countries " + kind, () -> new TreeSet<>(Locale.getISOCountries(kind)));
        step("three of none", () -> new Locale("xx").getISO3Language());
        step("three of no place", () -> new Locale("en", "XY").getISO3Country());
        step("three of three", () -> new Locale("fil").getISO3Language() + "|" + Locale.ROOT.getISO3Language() + "|" + Locale.ROOT.getISO3Country());
        for (String tag : new String[] {"de-DE", "fr-FR", "es-ES", "ru-RU", "uk-UA", "ja-JP", "ko-KR", "zh-Hans-CN", "zh-TW", "pt-BR", "ar-EG", "pl-PL", "en-GB", "cs-CZ"}) {
            Locale l = Locale.forLanguageTag(tag);
            step("own " + tag, () -> l.getDisplayLanguage(l) + "|" + l.getDisplayCountry(l) + "|" + l.getDisplayName(l));
        }

        step("defaults", () -> {
            StringBuilder out = new StringBuilder();
            Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY);
            out.append(Locale.getDefault()).append(Locale.getDefault(Locale.Category.FORMAT)).append(Locale.getDefault(Locale.Category.DISPLAY));
            Locale.setDefault(Locale.FRANCE);
            out.append(Locale.getDefault()).append(Locale.getDefault(Locale.Category.FORMAT)).append(Locale.getDefault(Locale.Category.DISPLAY));
            Locale.setDefault(Locale.US);
            return out;
        });
        step("no default", () -> { Locale.setDefault(null); return null; });
        step("no default kind", () -> { Locale.setDefault(null, Locale.US); return null; });
        step("available", () -> Arrays.asList(Locale.getAvailableLocales()).containsAll(Arrays.asList(Locale.US, Locale.GERMANY, Locale.JAPAN, Locale.ROOT)) + " " + Locale.availableLocales().anyMatch(Locale.UK::equals));

        String[] wishes = {"ja,en;q=0.4", "Accept-Language: fr-CH, fr;q=0.9, en;q=0.8, de;q=0.7, *;q=0.5", "iw,en-US;q=0.5", "de-AT,de-*;q=0.9,*-CH;q=0.1", "en;q=0", "en-*-US", "zh-Hant-TW;q=0.3,zh"};
        List<Locale> have = new ArrayList<>();
        List<String> names = Arrays.asList("de-DE", "de-Latn-DE", "de-CH", "en", "en-US", "en-Latn-US", "fr-CH", "he", "zh-Hant", "zh", "EN-gb", "en-US");
        for (String name : names) have.add(Locale.forLanguageTag(name));
        for (String wish : wishes) {
            step("parse " + wish, () -> LanguageRange.parse(wish));
            for (Locale.FilteringMode mode : Locale.FilteringMode.values()) {
                step(mode + " " + wish, () -> Locale.filterTags(LanguageRange.parse(wish), names, mode));
            }
            step("locales " + wish, () -> Locale.filter(LanguageRange.parse(wish), have));
            step("lookup " + wish, () -> Locale.lookupTag(LanguageRange.parse(wish), names) + " " + Locale.lookup(LanguageRange.parse(wish), have));
        }
        for (String bad : new String[] {"", "en;q=2", "en;q=x", "e_n", "en-toolongpart", "1n", "en,,de", "en;q=-1"}) step("bad wish " + bad, () -> LanguageRange.parse(bad));
        step("bad range", () -> new LanguageRange("a_b"));
        step("bad weight", () -> new LanguageRange("en", 1.5));
        step("range", () -> new LanguageRange("EN-us", 0.5).getRange() + new LanguageRange("en").getWeight() + new LanguageRange("en").equals(new LanguageRange("EN")) + (new LanguageRange("en").hashCode() == new LanguageRange("en", 1).hashCode()));
        Map<String, List<String>> also = new HashMap<>();
        also.put("zh", Arrays.asList("zh", "zh-Hans"));
        also.put("zh-HK", Collections.singletonList("yue"));
        step("equivalents", () -> LanguageRange.mapEquivalents(LanguageRange.parse("zh-CN,zh-HK;q=0.5,en;q=0.1"), also) + " " + LanguageRange.parse("zh", also));

        for (String code : new String[] {"USD", "EUR", "JPY", "GBP", "KWD", "CLF", "XXX", "XAU", "DEM", "PLN", "INR", "BRL", "ALL"}) {
            Currency c = Currency.getInstance(code);
            step(code, () -> c + " " + c.getNumericCode() + " " + c.getNumericCodeAsString() + " " + c.getDefaultFractionDigits() + " " + c.getSymbol(Locale.US) + " " + c.getDisplayName(Locale.US) + " " + (c == Currency.getInstance(code)));
        }
        for (String bad : new String[] {"ZZZ", "", "EURO"}) step("no money " + bad, () -> Currency.getInstance(bad));
        step("null money", () -> Currency.getInstance((String) null));
        for (String land : new String[] {"US", "DE", "JP", "AQ", "XX", "", "CH", "PL"}) step("money of " + land, () -> Currency.getInstance(new Locale("", land)));
        step("signs", () -> Currency.getInstance("PLN").getSymbol(new Locale("pl", "PL")) + Currency.getInstance("CAD").getSymbol(Locale.CANADA) + Currency.getInstance("USD").getSymbol(Locale.CANADA) + Currency.getInstance("JPY").getSymbol(Locale.JAPAN) + Currency.getInstance("GBP").getSymbol(Locale.UK) + Currency.getInstance("RUB").getSymbol(new Locale("ru", "RU")));
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Money all = new Money();
        all.run();
        System.out.print(all);
    }
}
