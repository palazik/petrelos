// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.stream.Stream;
import petrel.World;

/** A language, and the place and the way in which it is spoken and written. */
public final class Locale implements Cloneable, java.io.Serializable {
    public static final char PRIVATE_USE_EXTENSION = 'x';
    public static final char UNICODE_LOCALE_EXTENSION = 'u';
    public static final Locale ENGLISH = new Locale("en");
    public static final Locale FRENCH = new Locale("fr");
    public static final Locale GERMAN = new Locale("de");
    public static final Locale ITALIAN = new Locale("it");
    public static final Locale JAPANESE = new Locale("ja");
    public static final Locale KOREAN = new Locale("ko");
    public static final Locale CHINESE = new Locale("zh");
    public static final Locale SIMPLIFIED_CHINESE = new Locale("zh", "CN");
    public static final Locale TRADITIONAL_CHINESE = new Locale("zh", "TW");
    public static final Locale FRANCE = new Locale("fr", "FR");
    public static final Locale GERMANY = new Locale("de", "DE");
    public static final Locale ITALY = new Locale("it", "IT");
    public static final Locale JAPAN = new Locale("ja", "JP");
    public static final Locale KOREA = new Locale("ko", "KR");
    public static final Locale UK = new Locale("en", "GB");
    public static final Locale US = new Locale("en", "US");
    public static final Locale CANADA = new Locale("en", "CA");
    public static final Locale CANADA_FRENCH = new Locale("fr", "CA");
    public static final Locale CHINA = SIMPLIFIED_CHINESE;
    public static final Locale PRC = SIMPLIFIED_CHINESE;
    public static final Locale TAIWAN = TRADITIONAL_CHINESE;
    public static final Locale ROOT = new Locale("", "");

    public enum Category { DISPLAY, FORMAT }
    public enum FilteringMode { AUTOSELECT_FILTERING, EXTENDED_FILTERING, IGNORE_EXTENDED_RANGES, MAP_EXTENDED_RANGES, REJECT_EXTENDED_RANGES }
    public enum IsoCountryCode { PART1_ALPHA2, PART1_ALPHA3, PART3 }

    /** Countries that are no more, in the four letters that they have now. */
    private static final String GONE = "AIDJ ANHH BQAQ BUMM BYAA CSHH CSXX CTKI DDDE DYBJ FQHH FXFR GEHH HVBF JTUM MIUM NHVU NQAQ NTHH PCHH PUUM PZPA RHZW SKIN SUHH TPTL VDVN WKUM YDYE YUCS ZRCD";

    private static volatile Locale chosen = US, shown = US, written = US;

    private final String language, script, country, variant;
    /** What follows a single letter in a tag, for each of these letters. */
    private final TreeMap<Character, String> more;
    private final transient Words words;

    Locale(String language, String script, String country, String variant, TreeMap<Character, String> more) {
        this.language = language;
        this.script = script;
        this.country = country;
        this.variant = variant;
        this.more = more;
        words = more.containsKey('u') ? new Words(more.get('u')) : null;
    }

    private static TreeMap<Character, String> none() { return new TreeMap<>(); }
    public Locale(String language) { this(language, "", ""); }
    public Locale(String language, String country) { this(language, country, ""); }
    public Locale(String language, String country, String variant) { this(today(lower(language)), "", upper(country), variant, old(language, country, Objects.requireNonNull(variant))); }

    private static String lower(String text) { return text.toLowerCase(ROOT); }
    private static String upper(String text) { return text.toUpperCase(ROOT); }

    /** Three languages had other codes once. */
    private static String today(String language) { return language.equals("iw") ? "he" : language.equals("ji") ? "yi" : language.equals("in") ? "id" : language; }

    /** Two old ways to ask for the calendar of Japan and the digits of Thailand. */
    private static TreeMap<Character, String> old(String language, String country, String variant) {
        TreeMap<Character, String> out = none();
        String all = lower(language) + upper(country) + variant;
        if (all.equals("jaJPJP")) out.put('u', "ca-japanese");
        if (all.equals("thTHTH")) out.put('u', "nu-thai");
        return out;
    }

    public static Locale of(String language, String country, String variant) { return new Locale(language, country, variant); }
    public static Locale of(String language, String country) { return new Locale(language, country, ""); }
    public static Locale of(String language) { return new Locale(language, "", ""); }

    public static Locale getDefault() { return chosen; }
    public static Locale getDefault(Category category) { return Objects.requireNonNull(category) == Category.DISPLAY ? shown : written; }

    public static synchronized void setDefault(Locale locale) {
        if (locale == null) throw new NullPointerException("Can't set default locale to NULL");
        chosen = shown = written = locale;
    }

    public static synchronized void setDefault(Category category, Locale locale) {
        if (category == null) throw new NullPointerException("Category cannot be NULL");
        if (locale == null) throw new NullPointerException("Can't set default locale to NULL");
        if (category == Category.DISPLAY) shown = locale;
        else written = locale;
    }

    public static Locale[] getAvailableLocales() { return World.known(); }
    public static Stream<Locale> availableLocales() { return Arrays.stream(getAvailableLocales()); }
    public static String[] getISOCountries() { return World.lands.keySet().toArray(new String[0]); }
    public static String[] getISOLanguages() { return World.languages.keySet().toArray(new String[0]); }

    public static Set<String> getISOCountries(IsoCountryCode kind) {
        Set<String> out = new HashSet<>();
        if (Objects.requireNonNull(kind) == IsoCountryCode.PART1_ALPHA2) out.addAll(World.lands.keySet());
        else if (kind == IsoCountryCode.PART3) out.addAll(Arrays.asList(GONE.split(" ")));
        else for (String code : World.lands.keySet()) out.add(World.part(World.lands, code, 0));
        return Collections.unmodifiableSet(out);
    }

    public String getLanguage() { return language; }
    public String getScript() { return script; }
    public String getCountry() { return country; }
    public String getVariant() { return variant; }
    public boolean hasExtensions() { return !more.isEmpty(); }
    public Locale stripExtensions() { return more.isEmpty() ? this : new Locale(language, script, country, variant, none()); }

    public String getExtension(char key) {
        if (!Tags.key(key)) throw new IllegalArgumentException("Ill-formed extension key: " + key);
        return more.get(Character.toLowerCase(key));
    }

    public Set<Character> getExtensionKeys() { return more.isEmpty() ? Collections.<Character>emptySet() : Collections.unmodifiableSet(more.keySet()); }
    public Set<String> getUnicodeLocaleAttributes() { return words == null ? Collections.<String>emptySet() : Collections.unmodifiableSet(words.attributes); }
    public Set<String> getUnicodeLocaleKeys() { return words == null ? Collections.<String>emptySet() : Collections.unmodifiableSet(words.types.keySet()); }

    public String getUnicodeLocaleType(String key) {
        if (!Tags.letters(key, 2, 2, true) ) throw new IllegalArgumentException("Ill-formed Unicode locale key: " + key);
        return words == null ? null : words.types.get(lower(key));
    }

    public String getISO3Language() {
        if (language.isEmpty() || language.length() == 3) return language;
        String code = World.part(World.languages, language, 0);
        if (code == null) throw new MissingResourceException("Couldn't find 3-letter language code for " + language, "FormatData_" + this, "ShortLanguage");
        return code;
    }

    public String getISO3Country() {
        if (country.isEmpty()) return "";
        String code = World.part(World.lands, country, 0);
        if (code == null) throw new MissingResourceException("Couldn't find 3-letter country code for " + country, "FormatData_" + this, "ShortCountry");
        return code;
    }

    private static Locale shown() { return getDefault(Category.DISPLAY); }
    public String getDisplayLanguage() { return getDisplayLanguage(shown()); }
    public String getDisplayLanguage(Locale in) { return language.isEmpty() ? "" : World.language(language, in); }
    public String getDisplayScript() { return getDisplayScript(shown()); }
    public String getDisplayScript(Locale in) { return script.isEmpty() ? "" : World.script(script, in); }
    public String getDisplayCountry() { return getDisplayCountry(shown()); }
    public String getDisplayCountry(Locale in) { return country.isEmpty() ? "" : World.land(country, in); }
    public String getDisplayVariant() { return getDisplayVariant(shown()); }

    public String getDisplayVariant(Locale in) {
        if (variant.isEmpty()) return "";
        StringJoiner out = new StringJoiner(comma(in));
        for (String one : variant.split("[_-]")) out.add(World.variant(one));
        return out.toString();
    }

    private static String comma(Locale in) { return in.language.equals("zh") ? "，" : in.language.equals("ja") ? "、" : ", "; }
    public String getDisplayName() { return getDisplayName(shown()); }

    public String getDisplayName(Locale in) {
        ArrayList<String> parts = new ArrayList<>();
        for (String one : new String[] {getDisplayLanguage(in), getDisplayScript(in), getDisplayCountry(in), getDisplayVariant(in)}) if (!one.isEmpty()) parts.add(one);
        if (words != null) parts.addAll(words.attributes);
        if (words != null) for (Map.Entry<String, String> one : words.types.entrySet()) parts.add(word(one.getKey(), one.getValue()));
        if (parts.isEmpty()) return "";
        return parts.size() == 1 ? parts.get(0) : parts.get(0) + " (" + String.join(comma(in), parts.subList(1, parts.size())) + ")";
    }

    private static String word(String key, String type) {
        String name = type.isEmpty() ? type : Character.toUpperCase(type.charAt(0)) + type.substring(1);
        if (type.isEmpty() || type.indexOf('-') >= 0) return (key.equals("ca") ? "Calendar" : key.equals("nu") ? "Numbers" : key) + ": " + type;
        switch (key) {
            case "ca": return type.equals("gregory") ? "Gregorian Calendar" : type.equals("iso8601") ? "ISO-8601 Calendar" : name + " Calendar";
            case "nu": return type.equals("latn") ? "Western Digits" : type.equals("arab") ? "Arabic-Indic Digits" : type.equals("deva") ? "Devanagari Digits" : name + " Digits";
            default: return key + ": " + type;
        }
    }

    public String toString() {
        boolean speaks = !language.isEmpty(), lives = !country.isEmpty(), both = speaks || lives;
        StringBuilder out = new StringBuilder(language);
        if (lives || speaks && !(variant.isEmpty() && script.isEmpty() && more.isEmpty())) out.append('_').append(country);
        if (!variant.isEmpty() && both) out.append('_').append(variant);
        if (!script.isEmpty() && both) out.append("_#").append(script);
        if (!more.isEmpty() && both) out.append(script.isEmpty() ? "_#" : "_").append(Tags.extensions(more));
        return out.toString();
    }

    public String toLanguageTag() { return Tags.write(language, script, country, variant, more); }
    public static Locale forLanguageTag(String tag) { return new Tags(Objects.requireNonNull(tag), false).locale(); }
    public static String caseFoldLanguageTag(String tag) { return Tags.fold(tag); }

    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new InternalError(e);
        }
    }

    public int hashCode() { return ((language.hashCode() * 31 + script.hashCode()) * 31 + country.hashCode()) * 31 + variant.hashCode() ^ more.hashCode(); }

    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof Locale)) return false;
        Locale one = (Locale) other;
        return language.equals(one.language) && script.equals(one.script) && country.equals(one.country) && variant.equals(one.variant) && more.equals(one.more);
    }

    /** What stands behind `u`: words alone, and keys with what they are set to. */
    static final class Words {
        final TreeSet<String> attributes = new TreeSet<>();
        final TreeMap<String, String> types = new TreeMap<>();

        Words(String text) {
            String key = null;
            for (String one : text.isEmpty() ? new String[0] : text.split("-")) {
                if (one.length() == 2) {
                    // A key that comes again is not heard.
                    key = types.containsKey(one) ? "" : one;
                    if (!key.isEmpty()) types.put(one, "");
                } else if (key == null) {
                    attributes.add(one);
                } else if (!key.isEmpty()) {
                    types.put(key, types.get(key).isEmpty() ? one : types.get(key) + "-" + one);
                }
            }
        }

        public String toString() {
            StringJoiner out = new StringJoiner("-");
            for (String one : attributes) out.add(one);
            for (Map.Entry<String, String> one : types.entrySet()) out.add(one.getValue().isEmpty() ? one.getKey() : one.getKey() + "-" + one.getValue());
            return out.toString();
        }
    }

    public static final class Builder {
        private String language = "", script = "", region = "", variant = "";
        private TreeMap<Character, String> more = none();

        public Builder() {}
        private static String checked(boolean good, String what, String value) { if (!good) throw new IllformedLocaleException("Ill-formed " + what + ": " + value, 0); return value; }

        public Builder setLocale(Locale locale) {
            String variant = locale.variant;
            TreeMap<Character, String> more = new TreeMap<>(locale.more);
            // The two old ways are written in the new one.
            if (locale.toString().equals("ja_JP_JP_#u-ca-japanese") || locale.toString().equals("th_TH_TH_#u-nu-thai")) variant = "";
            if (locale.toString().equals("no_NO_NY")) {
                clear();
                language = "nn";
                region = "NO";
                return this;
            }
            if (!locale.language.isEmpty()) checked(Tags.letters(locale.language, 2, 8, false), "language", locale.language);
            if (!locale.country.isEmpty()) checked(Tags.region(locale.country), "region", locale.country);
            if (!variant.isEmpty()) checkVariant(variant);
            language = locale.language;
            script = locale.script;
            region = locale.country;
            this.variant = variant;
            this.more = more;
            return this;
        }

        public Builder setLanguageTag(String tag) {
            clear();
            if (tag == null) return this;
            Tags all = new Tags(tag, true);
            language = all.language;
            script = all.script;
            region = all.region;
            variant = all.variant;
            more = all.more;
            return this;
        }

        public Builder setLanguage(String text) { language = text == null || text.isEmpty() ? "" : today(lower(checked(Tags.letters(text, 2, 8, false), "language", text))); return this; }
        public Builder setScript(String text) { script = text == null || text.isEmpty() ? "" : Tags.title(checked(Tags.letters(text, 4, 4, false), "script", text)); return this; }
        public Builder setRegion(String text) { region = text == null || text.isEmpty() ? "" : upper(checked(Tags.region(text), "region", text)); return this; }

        private static void checkVariant(String text) {
            int at = 0;
            for (String one : text.split("[-_]", -1)) {
                if (!Tags.variant(one)) throw new IllformedLocaleException("Ill-formed variant: " + text, at);
                at += one.length() + 1;
            }
        }

        public Builder setVariant(String text) {
            if (text != null && !text.isEmpty()) checkVariant(text);
            variant = text == null ? "" : text.replace('-', '_');
            return this;
        }

        public Builder setExtension(char key, String value) {
            if (!Tags.key(key)) throw new IllformedLocaleException("Ill-formed extension key: " + key, 0);
            key = Character.toLowerCase(key);
            if (value == null || value.isEmpty()) {
                more.remove(key);
                return this;
            }
            String plain = lower(value.replace('_', '-'));
            int at = 0;
            for (String one : plain.split("-", -1)) {
                if (!Tags.letters(one, key == 'x' ? 1 : 2, 8, true)) throw new IllformedLocaleException("Ill-formed extension value: " + one, at);
                at += one.length() + 1;
            }
            more.put(key, key == 'u' ? new Words(plain).toString() : plain);
            return this;
        }

        private Words words() { return new Words(more.getOrDefault('u', "")); }

        private Builder keep(Words words) {
            if (words.toString().isEmpty()) more.remove('u');
            else more.put('u', words.toString());
            return this;
        }

        public Builder setUnicodeLocaleKeyword(String key, String type) {
            checked(Tags.letters(key, 2, 2, true), "Unicode locale keyword key", key);
            Words words = words();
            if (type == null) {
                words.types.remove(lower(key));
                return keep(words);
            }
            String plain = lower(type.replace('_', '-'));
            if (!plain.isEmpty()) for (String one : plain.split("-", -1)) checked(Tags.letters(one, 3, 8, true), "Unicode locale keyword type", type);
            words.types.put(lower(key), plain);
            return keep(words);
        }

        public Builder addUnicodeLocaleAttribute(String one) {
            Words words = words();
            words.attributes.add(lower(checked(Tags.letters(Objects.requireNonNull(one), 3, 8, true), "Unicode locale attribute", one)));
            return keep(words);
        }

        public Builder removeUnicodeLocaleAttribute(String one) {
            Words words = words();
            words.attributes.remove(lower(checked(Tags.letters(Objects.requireNonNull(one), 3, 8, true), "Unicode locale attribute", one)));
            return keep(words);
        }

        public Builder clear() {
            language = script = region = variant = "";
            return clearExtensions();
        }

        public Builder clearExtensions() { more = none(); return this; }
        public Locale build() { return new Locale(language, script, region, variant, new TreeMap<>(more)); }
    }

    /** One wish of a list of languages, and how strong it is. */
    public static final class LanguageRange {
        public static final double MAX_WEIGHT = 1.0;
        public static final double MIN_WEIGHT = 0.0;
        private final String range;
        private final double weight;

        public LanguageRange(String range) { this(range, MAX_WEIGHT); }

        public LanguageRange(String range, double weight) {
            if (!(weight >= MIN_WEIGHT && weight <= MAX_WEIGHT)) throw new IllegalArgumentException("weight=" + weight);
            this.range = lower(Objects.requireNonNull(range));
            this.weight = weight;
            String[] parts = this.range.split("-", -1);
            for (int i = 0; i < parts.length; i++) if (!parts[i].equals("*") && !Tags.letters(parts[i], 1, 8, i > 0)) throw new IllegalArgumentException("range=" + this.range);
        }

        public String getRange() { return range; }
        public double getWeight() { return weight; }

        public static List<LanguageRange> parse(String text) {
            String all = lower(text.replace(" ", ""));
            if (all.startsWith("accept-language:")) all = all.substring(16);
            ArrayList<LanguageRange> out = new ArrayList<>();
            HashSet<String> had = new HashSet<>();
            for (String one : all.split(",")) {
                int mark = one.indexOf(";q=");
                String range = mark < 0 ? one : one.substring(0, mark);
                double weight = MAX_WEIGHT;
                if (mark >= 0) {
                    try {
                        weight = Double.parseDouble(one.substring(mark + 3));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("weight=\"" + one.substring(mark + 3) + "\" for language range \"" + range + "\"");
                    }
                    if (weight < MIN_WEIGHT || weight > MAX_WEIGHT) throw new IllegalArgumentException("weight=" + weight + " for language range \"" + range + "\". It must be between " + MIN_WEIGHT + " and " + MAX_WEIGHT + ".");
                }
                for (String same : same(range)) if (had.add(same)) place(out, new LanguageRange(same, weight));
            }
            return out;
        }

        /** The stronger ones come first, and those that are alike stay as they came. */
        private static void place(ArrayList<LanguageRange> all, LanguageRange one) {
            int i = all.size();
            while (i > 0 && all.get(i - 1).weight < one.weight) i--;
            all.add(i, one);
        }

        /** A range, and what it was called before or is called now. */
        private static List<String> same(String range) {
            String[][] pairs = {{"he", "iw"}, {"yi", "ji"}, {"id", "in"}};
            int end = range.indexOf('-');
            String language = end < 0 ? range : range.substring(0, end), rest = range.substring(language.length());
            for (String[] pair : pairs) for (int i = 0; i < 2; i++) if (pair[i].equals(language)) return Arrays.asList(range, pair[1 - i] + rest);
            return Collections.singletonList(range);
        }

        public static List<LanguageRange> parse(String text, Map<String, List<String>> also) { return mapEquivalents(parse(text), also); }

        public static List<LanguageRange> mapEquivalents(List<LanguageRange> all, Map<String, List<String>> also) {
            if (all.isEmpty()) return new ArrayList<>();
            if (also == null || also.isEmpty()) return new ArrayList<>(all);
            HashMap<String, List<String>> known = new HashMap<>();
            for (Map.Entry<String, List<String>> one : also.entrySet()) known.put(lower(one.getKey()), one.getValue());
            ArrayList<LanguageRange> out = new ArrayList<>();
            for (LanguageRange one : all) {
                String start = one.range;
                while (!start.isEmpty() && !known.containsKey(start)) start = start.lastIndexOf('-') < 0 ? "" : start.substring(0, start.lastIndexOf('-'));
                if (start.isEmpty()) out.add(one);
                else for (String other : known.get(start)) out.add(new LanguageRange(lower(other) + one.range.substring(start.length()), one.weight));
            }
            return out;
        }

        public int hashCode() { return 37 * (37 * 17 + range.hashCode()) + Double.hashCode(weight); }
        public boolean equals(Object other) { return this == other || other instanceof LanguageRange && range.equals(((LanguageRange) other).range) && weight == ((LanguageRange) other).weight; }
        public String toString() { return weight == MAX_WEIGHT ? range : range + ";q=" + weight; }
    }

    public static List<Locale> filter(List<LanguageRange> wishes, Collection<Locale> all) { return filter(wishes, all, FilteringMode.AUTOSELECT_FILTERING); }

    public static List<Locale> filter(List<LanguageRange> wishes, Collection<Locale> all, FilteringMode mode) {
        ArrayList<String> tags = new ArrayList<>();
        for (Locale one : all) tags.add(one.toLanguageTag());
        ArrayList<Locale> out = new ArrayList<>();
        for (String tag : Tags.filter(wishes, tags, mode)) out.add(forLanguageTag(tag));
        return out;
    }

    public static List<String> filterTags(List<LanguageRange> wishes, Collection<String> all) { return filterTags(wishes, all, FilteringMode.AUTOSELECT_FILTERING); }
    public static List<String> filterTags(List<LanguageRange> wishes, Collection<String> all, FilteringMode mode) { return Tags.filter(wishes, all, mode); }

    public static Locale lookup(List<LanguageRange> wishes, Collection<Locale> all) {
        ArrayList<String> tags = new ArrayList<>();
        for (Locale one : all) tags.add(one.toLanguageTag());
        String tag = Tags.lookup(wishes, tags);
        return tag == null ? null : forLanguageTag(tag);
    }

    public static String lookupTag(List<LanguageRange> wishes, Collection<String> all) { return Tags.lookup(wishes, all); }
}
