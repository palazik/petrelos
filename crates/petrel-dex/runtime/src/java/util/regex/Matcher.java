// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.regex;

public final class Matcher implements MatchResult {
    private Pattern pattern;
    private String text;
    private int[] groups;
    private boolean found;
    private int start, end;
    /** Where the next search begins, and where the next replacement does. */
    private int from, appended;
    /** What the last search said, and how it is to see the ends. */
    private int said, bounds;

    Matcher(Pattern pattern, CharSequence text) {
        usePattern(pattern);
        reset(text);
    }

    public Matcher usePattern(Pattern pattern) {
        if (pattern == null) throw new IllegalArgumentException("Pattern cannot be null");
        this.pattern = pattern;
        groups = new int[petrel.Pattern.groups(pattern.peer) * 2 + 2];
        found = false;
        return this;
    }

    public Pattern pattern() { return pattern; }

    public Matcher reset(CharSequence text) {
        this.text = text.toString();
        return reset();
    }

    public Matcher reset() {
        return region(0, text.length());
    }

    public Matcher region(int start, int end) {
        if (start < 0 || start > text.length()) throw new IndexOutOfBoundsException("start");
        if (end < 0 || end > text.length()) throw new IndexOutOfBoundsException("end");
        if (start > end) throw new IndexOutOfBoundsException("start > end");
        this.start = from = start;
        this.end = end;
        appended = 0;
        found = false;
        return this;
    }

    public int regionStart() { return start; }
    public int regionEnd() { return end; }
    public boolean hitEnd() { return (said & 2) != 0; }
    public boolean requireEnd() { return (said & 4) != 0; }
    public Matcher useTransparentBounds(boolean on) { bounds = bounds & petrel.Pattern.FREE | (on ? petrel.Pattern.LOOKS_OUT : 0); return this; }
    public Matcher useAnchoringBounds(boolean on) { bounds = bounds & petrel.Pattern.LOOKS_OUT | (on ? 0 : petrel.Pattern.FREE); return this; }
    public boolean hasTransparentBounds() { return (bounds & petrel.Pattern.LOOKS_OUT) != 0; }
    public boolean hasAnchoringBounds() { return (bounds & petrel.Pattern.FREE) == 0; }

    private boolean search(int at, int mode) {
        if (at > end) {
            found = false;
            return false;
        }
        said = petrel.Pattern.search(pattern.peer, text, at, start, end, mode | bounds, groups);
        found = (said & 1) != 0;
        if (found) from = groups[1] == groups[0] ? groups[1] + 1 : groups[1];
        return found;
    }

    public boolean find() { return search(from, petrel.Pattern.FIND); }
    public boolean matches() { return search(start, petrel.Pattern.WHOLE); }
    public boolean lookingAt() { return search(start, petrel.Pattern.START); }

    public boolean find(int at) {
        if (at < 0 || at > text.length()) throw new IndexOutOfBoundsException("Illegal start index");
        reset();
        return search(at, petrel.Pattern.FIND);
    }

    private int place(int group, int side) {
        if (!found) throw new IllegalStateException("No match found");
        if (group < 0 || group > groupCount()) throw new IndexOutOfBoundsException("No group " + group);
        return groups[group * 2 + side];
    }

    private int named(String name) {
        java.util.Objects.requireNonNull(name, "Group name");
        int group = petrel.Pattern.group(pattern.peer, name);
        if (group < 0) throw new IllegalArgumentException("No group with name <" + name + ">");
        return group;
    }

    public int groupCount() { return groups.length / 2 - 1; }
    public int start() { return place(0, 0); }
    public int end() { return place(0, 1); }
    public int start(int group) { return place(group, 0); }
    public int end(int group) { return place(group, 1); }
    public int start(String name) { return place(named(name), 0); }
    public int end(String name) { return place(named(name), 1); }
    public String group() { return group(0); }
    public String group(String name) { return group(named(name)); }

    public String group(int group) {
        int start = place(group, 0);
        return start < 0 ? null : text.substring(start, place(group, 1));
    }

    public MatchResult toMatchResult() {
        Matcher copy = new Matcher(pattern, text);
        copy.found = found;
        copy.groups = groups.clone();
        return copy;
    }

    public static String quoteReplacement(String text) {
        return text.replace("\\", "\\\\").replace("$", "\\$");
    }

    private void expand(StringBuilder out, String with) {
        for (int i = 0; i < with.length(); i++) {
            char c = with.charAt(i);
            if (c == '\\') {
                if (++i == with.length()) throw new IllegalArgumentException("character to be escaped is missing");
                out.append(with.charAt(i));
            } else if (c != '$') {
                out.append(c);
            } else if (i + 1 < with.length() && with.charAt(i + 1) == '{') {
                int close = with.indexOf('}', i);
                if (close < 0) throw new IllegalArgumentException("named capturing group is missing trailing '}'");
                String name = with.substring(i + 2, close);
                if (petrel.Pattern.group(pattern.peer, name) < 0) throw new IllegalArgumentException("No group with name {" + name + "}");
                String part = group(name);
                if (part != null) out.append(part);
                i = close;
            } else {
                if (i + 1 == with.length() || !Character.isDigit(with.charAt(i + 1))) {
                    throw new IllegalArgumentException(i + 1 == with.length() ? "Illegal group reference: group index is missing" : "Illegal group reference");
                }
                int group = with.charAt(++i) - '0';
                if (group > groupCount()) throw new IndexOutOfBoundsException("No group " + group);
                while (i + 1 < with.length() && Character.isDigit(with.charAt(i + 1))) {
                    int longer = group * 10 + with.charAt(i + 1) - '0';
                    if (longer > groupCount()) break;
                    group = longer;
                    i++;
                }
                String part = group(group);
                if (part != null) out.append(part);
            }
        }
    }

    public Matcher appendReplacement(StringBuffer out, String with) {
        StringBuilder text = new StringBuilder();
        appendReplacement(text, with);
        out.append(text);
        return this;
    }

    public Matcher appendReplacement(StringBuilder out, String with) {
        out.append(text, appended, start());
        expand(out, with);
        appended = end();
        return this;
    }

    public StringBuffer appendTail(StringBuffer out) { return out.append(text, appended, text.length()); }
    public StringBuilder appendTail(StringBuilder out) { return out.append(text, appended, text.length()); }
    public String replaceAll(String with) { return replace(with, Integer.MAX_VALUE); }
    public String replaceFirst(String with) { return replace(with, 1); }

    private String replace(String with, int most) {
        reset();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < most && find(); i++) appendReplacement(out, with);
        return appendTail(out).toString();
    }
    public boolean hasMatch() { return found; }
    public java.util.Map<String, Integer> namedGroups() { return pattern.namedGroups(); }

    public String toString() {
        return "java.util.regex.Matcher[pattern=" + pattern + " region=" + start + "," + end + " lastmatch=" + (found && group() != null ? group() : "") + "]";
    }

    private String replace(java.util.function.Function<MatchResult, String> with, int most) {
        java.util.Objects.requireNonNull(with);
        reset();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < most && find(); i++) appendReplacement(out, with.apply(this));
        return appendTail(out).toString();
    }

    public String replaceAll(java.util.function.Function<MatchResult, String> with) { return replace(with, Integer.MAX_VALUE); }
    public String replaceFirst(java.util.function.Function<MatchResult, String> with) { return replace(with, 1); }

    /** Looks for each one when it is asked for. */
    public java.util.stream.Stream<MatchResult> results() {
        reset();
        return java.util.stream.Stream.petrelOf(new java.util.Iterator<MatchResult>() {
            private boolean looked, more;

            public boolean hasNext() {
                if (!looked) more = find();
                looked = true;
                return more;
            }

            public MatchResult next() {
                if (!hasNext()) throw new java.util.NoSuchElementException();
                looked = false;
                return toMatchResult();
            }
        });
    }
}
