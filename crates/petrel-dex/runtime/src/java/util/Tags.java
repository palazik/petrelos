// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** Reads and writes the tags of BCP 47, like `zh-Hant-TW`, and chooses among them as RFC 4647 says. */
final class Tags {
    /** Tags from before there were rules, and what they are now. */
    private static final String[] OLD = {"art-lojban", "jbo", "cel-gaulish", "xtg-x-cel-gaulish", "en-gb-oed", "en-GB-x-oed", "i-ami", "ami", "i-bnn", "bnn",
        "i-default", "en-x-i-default", "i-enochian", "und-x-i-enochian", "i-hak", "hak", "i-klingon", "tlh", "i-lux", "lb", "i-mingo", "see-x-i-mingo",
        "i-navajo", "nv", "i-pwn", "pwn", "i-tao", "tao", "i-tay", "tay", "i-tsu", "tsu", "no-bok", "nb", "no-nyn", "nn", "sgn-be-fr", "sfb", "sgn-be-nl", "vgt",
        "sgn-ch-de", "sgg", "zh-guoyu", "cmn", "zh-hakka", "hak", "zh-min", "nan-x-zh-min", "zh-min-nan", "nan", "zh-xiang", "hsn"};

    String language = "", script = "", region = "", variant = "";
    final TreeMap<Character, String> more = new TreeMap<>();
    private final String[] parts;
    private int next;

    Tags(String text, boolean strict) {
        String tag = text;
        for (int i = 0; i < OLD.length; i += 2) if (OLD[i].equalsIgnoreCase(text)) tag = OLD[i + 1];
        parts = tag.split("-", -1);
        read();
        if (strict && next < parts.length) {
            int at = 0;
            for (int i = 0; i < next; i++) at += parts[i].length() + 1;
            String bad = parts[next], why = bad.isEmpty() ? "Empty subtag" : bad.equalsIgnoreCase("x") ? "Incomplete privateuse" : bad.length() == 1 && next > 0 ? "Incomplete extension '" + bad + "'" : "Invalid subtag: " + bad;
            throw new IllformedLocaleException(why, at);
        }
    }

    private String now() { return next < parts.length ? parts[next] : ""; }

    private void read() {
        if (letters(now(), 2, 8, false)) {
            language = parts[next++].toLowerCase(Locale.ROOT);
            // The first of up to three narrower languages is the one that counts.
            if (language.length() <= 3) for (int i = 0; i < 3 && letters(now(), 3, 3, false); i++, next++) if (i == 0) language = now().toLowerCase(Locale.ROOT);
            if (language.equals("und")) language = "";
            language = language.equals("iw") ? "he" : language.equals("ji") ? "yi" : language.equals("in") ? "id" : language;
            if (letters(now(), 4, 4, false)) script = title(parts[next++]);
            if (region(now())) region = parts[next++].toUpperCase(Locale.ROOT);
            StringJoiner variants = new StringJoiner("_");
            while (variant(now())) variants.add(parts[next++]);
            variant = variants.toString();
            while (now().length() == 1 && key(now().charAt(0)) && !now().equalsIgnoreCase("x") && !more.containsKey(Character.toLowerCase(now().charAt(0)))) if (!extension(2)) return;
        }
        if (now().equalsIgnoreCase("x")) extension(1);
        old();
    }

    private boolean extension(int least) {
        int start = next++;
        StringJoiner all = new StringJoiner("-");
        while (letters(now(), least, 8, true)) all.add(parts[next++].toLowerCase(Locale.ROOT));
        if (next == start + 1) {
            next = start;
            return false;
        }
        char key = Character.toLowerCase(parts[start].charAt(0));
        more.put(key, key == 'u' ? new Locale.Words(all.toString()).toString() : all.toString());
        return true;
    }

    /** What could not be said as a variant hides among the private words. */
    private void old() {
        String own = more.get('x');
        if (own == null) return;
        int at = own.equals("lvariant") || own.startsWith("lvariant-") ? 0 : own.indexOf("-lvariant-") + 1;
        if (at == 0 && !own.startsWith("lvariant-")) return;
        // The words are taken as they were written, as a variant may have large letters.
        StringJoiner words = new StringJoiner("_");
        int count = own.substring(at).split("-").length - 1;
        for (int i = next - count; i < next; i++) words.add(parts[i]);
        variant = variant.isEmpty() ? words.toString() : variant + "_" + words;
        if (at == 0) more.remove('x');
        else more.put('x', own.substring(0, at - 1));
    }

    Locale locale() {
        TreeMap<Character, String> all = more;
        return new Locale(language, script, region, variant, all);
    }

    static boolean letters(String text, int least, int most, boolean digits) {
        if (text.length() < least || text.length() > most) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || digits && c >= '0' && c <= '9')) return false;
        }
        return true;
    }

    private static boolean digit(char c) { return c >= '0' && c <= '9'; }
    static boolean key(char c) { return digit(c) || letters(String.valueOf(c), 1, 1, false); }
    static boolean region(String text) { return letters(text, 2, 2, false) || text.length() == 3 && digit(text.charAt(0)) && digit(text.charAt(1)) && digit(text.charAt(2)); }
    static boolean variant(String text) { return letters(text, 5, 8, true) || letters(text, 4, 4, true) && digit(text.charAt(0)); }
    static String title(String text) { return Character.toUpperCase(text.charAt(0)) + text.substring(1).toLowerCase(Locale.ROOT); }

    static String extensions(Map<Character, String> more) {
        StringJoiner out = new StringJoiner("-");
        for (Map.Entry<Character, String> one : more.entrySet()) if (one.getKey() != 'x') out.add(one.getKey() + "-" + one.getValue());
        if (more.containsKey('x')) out.add("x-" + more.get('x'));
        return out.toString();
    }

    static String write(String language, String script, String country, String variant, TreeMap<Character, String> more) {
        if (language.equals("no") && country.equals("NO") && variant.equals("NY")) {
            language = "nn";
            variant = "";
        }
        StringBuilder out = new StringBuilder(letters(language, 2, 8, false) ? language : "");
        if (!script.isEmpty()) out.append('-').append(script);
        if (region(country)) out.append('-').append(country);
        StringBuilder own = new StringBuilder();
        boolean good = true;
        for (String one : variant.isEmpty() ? new String[0] : variant.split("[-_]", -1)) {
            good &= variant(one);
            if (good) out.append('-').append(one);
            else if (letters(one, 1, 8, true)) own.append('-').append(one);
            else break;
        }
        TreeMap<Character, String> rest = new TreeMap<>(more);
        String words = rest.remove('x');
        if (!rest.isEmpty()) out.append('-').append(extensions(rest));
        if (words == null && own.length() == 0) return out.length() == 0 ? "und" : out.charAt(0) == '-' ? "und" + out : out.toString();
        if (out.length() > 0) out.append('-');
        out.append("x");
        if (words != null) out.append('-').append(words);
        if (own.length() > 0) out.append("-lvariant").append(own);
        return out.charAt(0) == '-' ? "und" + out : out.toString();
    }

    /** Writes a tag in large and small letters as it is usual, without a change of anything else. */
    static String fold(String tag) {
        try {
            new Tags(tag, true);
        } catch (IllformedLocaleException e) {
            throw new IllformedLocaleException("Ill formed tag: " + e.getMessage().replaceAll(" .at index [0-9]+.$", ""));
        }
        for (int i = 0; i < OLD.length; i += 2) if (OLD[i].equalsIgnoreCase(tag)) return OLD[i].startsWith("sgn") ? "sgn-" + OLD[i].substring(4).toUpperCase(Locale.ROOT) : OLD[i].equals("en-gb-oed") ? "en-GB-oed" : OLD[i];
        String[] parts = tag.split("-");
        boolean plain = false, own = false;
        for (int i = 0; i < parts.length; i++) {
            if (own) continue;
            plain |= parts[i].length() == 1;
            own = parts[i].equalsIgnoreCase("x");
            parts[i] = plain || i == 0 ? parts[i].toLowerCase(Locale.ROOT) : parts[i].length() == 2 ? parts[i].toUpperCase(Locale.ROOT) : letters(parts[i], 4, 4, false) ? title(parts[i]) : variant(parts[i]) ? parts[i] : parts[i].toLowerCase(Locale.ROOT);
        }
        return String.join("-", parts);
    }

    private static boolean wide(String range) { return !range.equals("*") && range.indexOf('*') >= 0; }

    static List<String> filter(List<Locale.LanguageRange> wishes, Collection<String> tags, Locale.FilteringMode mode) {
        if (wishes.isEmpty() || tags.isEmpty()) return new ArrayList<>();
        boolean any = false;
        for (Locale.LanguageRange one : wishes) any |= wide(one.getRange());
        boolean extended = mode == Locale.FilteringMode.EXTENDED_FILTERING || any && mode == Locale.FilteringMode.AUTOSELECT_FILTERING;
        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        LinkedHashMap<String, String> left = new LinkedHashMap<>();
        HashSet<String> never = new HashSet<>();
        for (String tag : tags) left.putIfAbsent(tag.toLowerCase(Locale.ROOT), tag);
        for (Locale.LanguageRange one : wishes) if (one.getWeight() == 0) never.add(one.getRange());
        for (Locale.LanguageRange one : wishes) {
            String range = one.getRange();
            if (!extended && wide(range)) {
                if (mode == Locale.FilteringMode.REJECT_EXTENDED_RANGES) throw new IllegalArgumentException("An extended range \"" + range + "\" found in REJECT_EXTENDED_RANGES mode.");
                if (mode == Locale.FilteringMode.IGNORE_EXTENDED_RANGES) continue;
                range = range.startsWith("*") ? "*" : range.replaceAll("-[*]", "");
            }
            if (one.getWeight() == 0) continue;
            for (Map.Entry<String, String> tag : left.entrySet()) {
                boolean no = false;
                for (String bad : never) no |= fits(bad, tag.getKey(), extended);
                if (!no && fits(range, tag.getKey(), extended)) out.putIfAbsent(tag.getKey(), tag.getValue());
            }
        }
        return new ArrayList<>(out.values());
    }

    private static boolean fits(String range, String tag, boolean extended) {
        if (range.equals("*")) return true;
        if (!extended) return tag.equals(range) || tag.startsWith(range + "-");
        String[] want = range.split("-"), have = tag.split("-");
        if (!want[0].equals("*") && !want[0].equals(have[0])) return false;
        int at = 1;
        for (int i = 1; i < want.length; ) {
            if (want[i].equals("*")) {
                i++;
            } else if (at == have.length) {
                return false;
            } else if (have[at].equals(want[i])) {
                i++;
                at++;
            } else if (have[at++].length() == 1) {
                return false;
            }
        }
        return true;
    }

    static String lookup(List<Locale.LanguageRange> wishes, Collection<String> tags) {
        for (Locale.LanguageRange one : wishes) {
            String range = one.getRange();
            if (range.equals("*") || one.getWeight() == 0) continue;
            String shape = range.replace("*", "[a-z0-9]{1,8}");
            while (!shape.isEmpty()) {
                for (String tag : tags) if (tag.toLowerCase(Locale.ROOT).matches(shape)) return tag;
                int end = shape.lastIndexOf('-');
                shape = end < 0 ? "" : shape.substring(0, end);
                if (shape.length() > 1 && shape.charAt(shape.length() - 2) == '-') shape = shape.substring(0, shape.length() - 2);
            }
        }
        return null;
    }
}
