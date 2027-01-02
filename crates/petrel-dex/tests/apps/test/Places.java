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

/** Languages, countries and money. */
public class Places implements Runnable {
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

    private static String all(Locale l) {
        return l + " | " + l.toLanguageTag() + " | " + l.getLanguage() + "," + l.getScript() + "," + l.getCountry() + "," + l.getVariant() + " | " + l.getExtensionKeys() + l.getUnicodeLocaleAttributes() + l.getUnicodeLocaleKeys() + " | " + l.getDisplayName(Locale.US);
    }

    private static Locale.Builder b() { return new Locale.Builder(); }

    public void run() {
        String[] tags = {"en", "en-US", "EN-us", "zh-hans-cn", "zh-Hant", "sr-Latn-RS", "de-1996", "de-DE-1901-1996", "es-419", "und", "und-US", "und-Latn", "", "-", "en-", "e", "en--US", "en-US-", "en_US", "x-abc-def", "x", "en-x-a",
            "en-US-u-ca-japanese", "en-US-u-CA-Japanese-nu-thai", "en-u-nu-thai-ca-gregory-abc", "en-u-zzz-aaa-ca-buddhist-ca-japanese", "en-a-bbb-u-ca-japanese-t-it-x-priv-ate", "en-t-it-a-bbb", "ja-JP-u-ca-japanese-x-lvariant-JP", "th-TH-u-nu-thai-x-lvariant-TH",
            "en-US-x-lvariant-Foo-bar", "en-US-x-a-lvariant-Foo", "i-klingon", "art-lojban", "zh-min-nan", "en-GB-oed", "no-bok", "i-default", "zh-cmn-CN", "zh-yue-HK", "iw-IL", "in", "ji", "he", "abcdefghi", "a1", "en-US-POSIX", "en-USA", "en-123",
            "en-Latn-Latn", "sl-rozaj-biske-1994", "de-1996-1996", "en-u", "en-a-u-ca", "en-u-ca", "mn-Cyrl-MN", "toolonglang-US", "ab-12x", "nb-NO", "no-NO", "pt-BR", "zh-HK"};
        for (String tag : tags) step("tag " + tag, () -> all(Locale.forLanguageTag(tag)));
        step("tag null", () -> Locale.forLanguageTag(null));
        for (String tag : tags) step("fold " + tag, () -> { String one = Locale.caseFoldLanguageTag(tag); return one.equals(tag) ? "same" : one; });
        for (String tag : tags) step("strict " + tag, () -> { String one = all(b().setLanguageTag(tag).build()); return one.equals(all(Locale.forLanguageTag(tag))) ? "same" : one; });

        Locale[] made = {new Locale("EN", "us"), new Locale("en", "", "POSIX"), new Locale("", "DE"), new Locale("", "", "x"), new Locale("ja", "JP", "JP"), new Locale("th", "TH", "TH"), new Locale("no", "NO", "NY"), new Locale("iw"), new Locale("en", "US", "a_b"),
            new Locale("en", "US", "POSIX_toolongvariant_x"), new Locale("e1", "USA", "Win"), new Locale("de", "DE", "1996_x_abcde"), Locale.of("fr"), Locale.of("fr", "CA"), Locale.of("es", "ES", "Traditional_WIN"), Locale.ROOT, Locale.PRC, Locale.TAIWAN};
        for (Locale l : made) step("made " + l, () -> all(l) + " | " + l.hasExtensions() + " " + l.stripExtensions() + " " + Locale.forLanguageTag(l.toLanguageTag()).equals(l));
        step("null language", () -> new Locale(null));
        step("null country", () -> new Locale("en", null));
        step("null variant", () -> new Locale("en", "US", null));
        step("equal", () -> new Locale("EN", "us").equals(Locale.US) + " " + Locale.US.equals(Locale.UK) + " " + Locale.US.equals(null) + " " + Locale.US.clone().equals(Locale.US) + " " + (new Locale("en", "US").hashCode() == Locale.US.hashCode()));

        step("build", () -> all(b().setLanguage("SR").setScript("latn").setRegion("rs").setVariant("abcde-12AB").setExtension('a', "Foo_bar").setExtension('X', "y-Z").setUnicodeLocaleKeyword("NU", "Thai").setUnicodeLocaleKeyword("ca", "").addUnicodeLocaleAttribute("Attr").build()));
        step("unbuild", () -> all(b().setLocale(Locale.forLanguageTag("en-US-u-abc-ca-japanese-nu-thai-a-bbb")).setUnicodeLocaleKeyword("nu", null).removeUnicodeLocaleAttribute("ABC").setExtension('a', "").setRegion(null).build()));
        step("cleared", () -> all(b().setLocale(Locale.forLanguageTag("en-US-a-bbb")).clearExtensions().build()) + all(b().setLocale(Locale.US).clear().build()));
        step("old ways", () -> all(b().setLocale(new Locale("ja", "JP", "JP")).build()) + all(b().setLocale(new Locale("no", "NO", "NY")).build()));
        for (String bad : new String[] {"e1", "en-US", "_"}) {
            step("language " + bad, () -> b().setLanguage(bad).build());
            step("script " + bad, () -> b().setScript(bad).build());
            step("region " + bad, () -> b().setRegion(bad).build());
            step("variant " + bad, () -> b().setVariant(bad).build());
            step("value " + bad, () -> b().setLanguage("en").setExtension('b', bad).build());
            step("private " + bad, () -> b().setLanguage("en").setExtension('x', bad).build());
            step("words " + bad, () -> b().setLanguage("en").setExtension('u', bad).build());
            step("keyword " + bad, () -> b().setLanguage("en").setUnicodeLocaleKeyword(bad, "abc").build());
            step("type " + bad, () -> b().setLanguage("en").setUnicodeLocaleKeyword("ca", bad).build());
            step("attribute " + bad, () -> b().setLanguage("en").addUnicodeLocaleAttribute(bad).build());
            step("locale " + bad, () -> b().setLocale(new Locale(bad)).build());
            step("locale of " + bad, () -> b().setLocale(new Locale("en", bad)).build());
        }
        step("key", () -> b().setExtension('_', "abc"));
        step("locale of a variant", () -> b().setLocale(new Locale("en", "US", "a")).build());
        step("where", () -> { try { b().setVariant("abcde-x"); return null; } catch (java.util.IllformedLocaleException e) { return e.getErrorIndex(); } });
        Locale full = Locale.forLanguageTag("de-DE-u-co-phonebk-ca-a-foo-bar-x-own-words");
        step("extension", () -> full.getExtension('u') + " " + full.getExtension('A') + " " + full.getExtension('x') + " " + full.getExtension('t'));
        step("bad extension", () -> full.getExtension('-'));
        step("word", () -> full.getUnicodeLocaleType("co") + " [" + full.getUnicodeLocaleType("CA") + "] " + full.getUnicodeLocaleType("nu"));
        step("bad word", () -> full.getUnicodeLocaleType("abc"));
        step("null word", () -> full.getUnicodeLocaleType(null));
        step("fixed keys", () -> full.getExtensionKeys().add('z'));
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Places all = new Places();
        all.run();
        System.out.print(all);
    }
}
