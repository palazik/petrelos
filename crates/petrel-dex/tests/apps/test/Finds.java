// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/** What can be asked about a pattern and its matches, beyond finding them. */
public class Finds implements Runnable {
    private final StringBuilder out = new StringBuilder();

    private void say(Object what) { out.append(what).append('\n'); }

    private interface Step { Object get() throws Throwable; }

    private void step(String name, Step what) {
        try {
            say(name + ": " + what.get());
        } catch (Throwable e) {
            say(name + ": " + e.getClass().getName() + ": " + e.getMessage());
        }
    }

    /** All matches, each with whether more text could change it. */
    private static String all(Matcher m) {
        StringBuilder s = new StringBuilder();
        while (m.find()) s.append(m.start()).append('-').append(m.end()).append(m.hitEnd() ? "h" : "").append(m.requireEnd() ? "r" : "").append(' ');
        return s + (m.hitEnd() ? "h" : "") + (m.requireEnd() ? "r" : "");
    }

    private static String how(boolean fits, Matcher m) { return fits + (m.hitEnd() ? " h" : "") + (m.requireEnd() ? " r" : ""); }

    public void run() {
        String[] patterns = {"a+", "a+?", "ab", "abc", "(ab)+", "a$", "\\bab", "ab\\b", "a|abc", "[a-c]*", "(a)(b)?\\2", "ab(?=c)", "ab(?!c)", "(?<=a)b", "(?<!a)b", ".*c", "^a", "\\z", "\\Z", "a{2,3}", "x?", "(?m)^b", "(?m)a$", "a++b", "\\Bb"};
        String[] texts = {"", "a", "ab", "abc", "aab", "aaa", "ab\n", "a\nb", "xaby", "cab"};
        for (String p : patterns) {
            StringBuilder s = new StringBuilder(p).append(" |");
            for (String t : texts) {
                Matcher m = Pattern.compile(p).matcher(t);
                s.append(' ').append(how(m.matches(), m)).append(',').append(how(m.lookingAt(), m)).append(';');
            }
            say(s);
        }
        for (String p : new String[] {"a+", "a$", "ab", "\\bab\\b", "b", "a|abc", "x", "[bc]"}) for (String t : texts) say(p + " in " + t.replace('\n', '/') + ": " + all(Pattern.compile(p).matcher(t)));
        for (String p : new String[] {"^bc$", "\\bbc\\b", "(?<=a)bc", "bc(?=d)", "(?<!a)bc", "bc(?!d)", "bc\\z", "(?m)^bc", "b.*"}) {
            StringBuilder s = new StringBuilder(p).append(" |");
            for (int k = 0; k < 4; k++) s.append(' ').append(all(Pattern.compile(p).matcher("abcd").region(1, 3).useTransparentBounds(k % 2 == 1).useAnchoringBounds(k < 2))).append(',');
            say(s);
        }
        step("state", () -> { Matcher m = Pattern.compile("(?<word>b+)(c)?").matcher("abbd"); String s = m + " " + m.hasTransparentBounds() + m.hasAnchoringBounds() + m.hasMatch(); m.find(); return s + m + m.hasMatch() + m.groupCount() + m.group("word") + m.start("word") + m.end("word") + m.group(2) + m.start(2); });
        step("names", () -> new TreeMap<>(Pattern.compile("(?<one>a)(b)(?<two>c)").namedGroups()));
        step("names of m", () -> new TreeMap<>(Pattern.compile("(?<one>a)(b)(?<two>c)").matcher("").namedGroups()));
        step("result", () -> { Matcher m = Pattern.compile("(?<one>a)(b)?").matcher("xa"); m.find(); MatchResult r = m.toMatchResult(); m.reset("zzz"); return r.group() + r.start() + r.end() + r.groupCount() + r.group(1) + r.group(2) + r.group("one") + r.start("one") + r.end("one") + r.hasMatch() + r.namedGroups(); });
        step("result none", () -> Pattern.compile("a").matcher("b").toMatchResult().start());
        step("no start", () -> Pattern.compile("a").matcher("b").start());
        step("no end", () -> Pattern.compile("a").matcher("b").end());
        step("no group", () -> Pattern.compile("a").matcher("b").group());
        step("no group 1", () -> Pattern.compile("a").matcher("b").group(1));
        step("bad group", () -> { Matcher m = Pattern.compile("a").matcher("a"); m.find(); return m.group(1); });
        step("bad start", () -> { Matcher m = Pattern.compile("a").matcher("a"); m.find(); return m.start(-1); });
        step("bad name", () -> { Matcher m = Pattern.compile("a").matcher("a"); m.find(); return m.group("x"); });
        step("null name", () -> { Matcher m = Pattern.compile("a").matcher("a"); m.find(); return m.group((String) null); });
        step("bad region", () -> Pattern.compile("a").matcher("aaa").region(2, 1));
        step("bad region start", () -> Pattern.compile("a").matcher("aaa").region(4, 5));
        step("bad region end", () -> Pattern.compile("a").matcher("aaa").region(1, 5));
        step("bad find", () -> Pattern.compile("a").matcher("aaa").find(4));
        step("bad pattern", () -> Pattern.compile("a").matcher("aaa").usePattern(null));
        step("bad flags", () -> Pattern.compile("a", 1024));
        step("change pattern", () -> { Matcher m = Pattern.compile("a").matcher("aab"); m.find(); m.usePattern(Pattern.compile("b")); return m.find() + " " + m.start(); });
        step("results", () -> Pattern.compile("\\d").matcher("1 2 3").results().map(MatchResult::group).collect(Collectors.toList()));
        step("replace", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll(r -> "<" + r.group("d") + ">"));
        step("replace first", () -> Pattern.compile("(\\d)").matcher("1 2 3").replaceFirst("$1$1"));
        step("replace name", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll("${d}!"));
        step("replace bad name", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll("${e}!"));
        step("replace bad", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll("$"));
        step("replace bad 2", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll("$x"));
        step("replace bad 3", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll("$2"));
        step("replace bad 4", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll("x\\"));
        step("replace bad 5", () -> Pattern.compile("(?<d>\\d)").matcher("1 2 3").replaceAll("${d"));
        step("split", () -> Arrays.toString(Pattern.compile("[,;]").split("a,b;;c,,")) + Arrays.toString(Pattern.compile("[,;]").split("a,b;;c,,", -1)) + Arrays.toString(Pattern.compile("[,;]").split("a,b;;c,,", 2)) + Arrays.toString(Pattern.compile("").split("abc")));
        step("split with", () -> Arrays.toString(Pattern.compile("[,;]").splitWithDelimiters("a,b;;c,,", 0)) + Arrays.toString(Pattern.compile("[,;]").splitWithDelimiters("a,b;;c,,", -1)) + Arrays.toString(Pattern.compile("[,;]").splitWithDelimiters("a,b;;c,,", 3)) + Arrays.toString(Pattern.compile("x").splitWithDelimiters("abc", 3)));
        step("string split with", () -> Arrays.toString("a1b22c".splitWithDelimiters("\\d+", 0)));
        step("stream", () -> Pattern.compile("-").splitAsStream("a-b-c").collect(Collectors.joining("+")) + Pattern.compile("b").asPredicate().test("abc") + Pattern.compile("b").asMatchPredicate().test("abc"));
        step("quote", () -> Pattern.quote("a\\Eb") + " " + Matcher.quoteReplacement("a$b\\c") + " " + Pattern.compile("a.", Pattern.LITERAL | Pattern.CASE_INSENSITIVE).matcher("xA.").find());
        step("append", () -> { Matcher m = Pattern.compile("o").matcher("foo bot"); StringBuilder s = new StringBuilder(); while (m.find()) m.appendReplacement(s, "0"); StringBuffer b = new StringBuffer(); m.reset(); m.find(); m.appendReplacement(b, "1"); return m.appendTail(s) + " " + m.appendTail(b); });
        for (String bad : new String[] {"(", "[a", "a{2", "*", "\\", "(?<n", "(?<1>a)", "a{3,2}", "[b-a]", "\\p{Nope}", "(?<a>x)(?<a>y)", "\\k<z>", "(?z)", ")", "a**", "[", "(?<=a+)b", "x{99999999999}", "[[a]", "a{", "a{,3}", "(?", "(?<=", "\\x1", "\\u12", "\\q", "[a&&", "\\k", "\\kz", "(?<a-b>x)", "(?i", "{", "a|*", "(*a)",
            "\\k<a", "\\x1g", "\\p{", "\\pX", "[\\", "(?P<n>x)", "x{2}{3}", "a+++", "a{1}*", "(?<>x)", "a)", "a{2,", "a{2x}", "x{5,1}y"}) step("bad " + bad, () -> Pattern.compile(bad).matcher("aaxxxxxx").find());
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Finds all = new Finds();
        all.run();
        System.out.print(all);
    }
}
