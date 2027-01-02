// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.regex;

import java.util.ArrayList;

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
    public static Pattern compile(String text, int flags) { return new Pattern(text, flags); }
    public static boolean matches(String pattern, CharSequence text) { return compile(pattern).matcher(text).matches(); }

    public static String quote(String text) {
        return "\\Q" + text.replace("\\E", "\\E\\\\E\\Q") + "\\E";
    }

    public Matcher matcher(CharSequence text) { return new Matcher(this, text); }
    public String pattern() { return text; }
    public String toString() { return text; }
    public int flags() { return flags; }
    public String[] split(CharSequence text) { return split(text, 0); }

    public String[] split(CharSequence text, int limit) {
        ArrayList<String> parts = new ArrayList<>();
        Matcher matcher = matcher(text);
        int from = 0;
        while ((limit <= 0 || parts.size() < limit - 1) && matcher.find()) {
            // An empty match at the very start splits nothing off.
            if (matcher.end() == 0) continue;
            parts.add(text.subSequence(from, matcher.start()).toString());
            from = matcher.end();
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
