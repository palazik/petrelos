// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.regex;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class Pattern implements java.io.Serializable {
    public static final int UNIX_LINES = 1, CASE_INSENSITIVE = 2, COMMENTS = 4, MULTILINE = 8, LITERAL = 16,
        DOTALL = 32, UNICODE_CASE = 64, CANON_EQ = 128, UNICODE_CHARACTER_CLASS = 256;

    private final String text;
    private final int flags;
    final petrel.Peer peer;

    private Pattern(String text, int flags) {
        this.text = text;
        this.flags = flags;
        try {
            peer = petrel.Pattern.compile(text, flags);
        } catch (IllegalArgumentException e) {
            String[] parts = e.getMessage().split(":", 2);
            throw new PatternSyntaxException(parts[parts.length - 1], text, parts.length < 2 ? -1 : Integer.parseInt(parts[0]));
        }
    }

    public static Pattern compile(String text) { return compile(text, 0); }
    public static Pattern compile(String text, int flags) {
        if ((flags & ~511) != 0) throw new IllegalArgumentException("Unknown flag 0x" + Integer.toHexString(flags));
        return new Pattern(text, flags);
    }

    public static boolean matches(String pattern, CharSequence text) { return compile(pattern).matcher(text).matches(); }

    public static String quote(String text) {
        return "\\Q" + text.replace("\\E", "\\E\\\\E\\Q") + "\\E";
    }

    public Matcher matcher(CharSequence text) { return new Matcher(this, text); }
    public String pattern() { return text; }
    public String toString() { return text; }
    public int flags() { return flags; }
    public String[] split(CharSequence text) { return split(text, 0); }

    public Map<String, Integer> namedGroups() {
        HashMap<String, Integer> out = new HashMap<>();
        for (String line : petrel.Pattern.names(peer).split("\n")) if (!line.isEmpty()) out.put(line.substring(0, line.indexOf('=')), Integer.parseInt(line.substring(line.indexOf('=') + 1)));
        return Collections.unmodifiableMap(out);
    }

    public String[] split(CharSequence text, int limit) { return split(text, limit, false); }
    public String[] splitWithDelimiters(CharSequence text, int limit) { return split(text, limit, true); }

    private String[] split(CharSequence text, int limit, boolean all) {
        ArrayList<String> parts = new ArrayList<>();
        Matcher matcher = matcher(text);
        int from = 0, count = 0;
        while ((limit <= 0 || count < limit - 1) && matcher.find()) {
            // An empty match at the very start splits nothing off.
            if (matcher.end() == 0) continue;
            parts.add(text.subSequence(from, matcher.start()).toString());
            if (all) parts.add(matcher.group());
            from = matcher.end();
            count++;
        }
        if (parts.isEmpty()) return new String[] {text.toString()};
        parts.add(text.subSequence(from, text.length()).toString());
        int size = parts.size();
        while (limit == 0 && size > 0 && parts.get(size - 1).isEmpty()) size--;
        return parts.subList(0, size).toArray(new String[size]);
    }

    public java.util.stream.Stream<String> splitAsStream(CharSequence text) {
        return java.util.Arrays.stream(split(text));
    }

    public java.util.function.Predicate<String> asPredicate() {
        return text -> matcher(text).find();
    }
    public java.util.function.Predicate<String> asMatchPredicate() { return text -> matcher(text).matches(); }
}
