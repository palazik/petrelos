// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.text.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/** Reading, writing and searching texts. */
public class Words implements Runnable {
    private final StringBuilder out = new StringBuilder();

    private void say(Object what) { out.append(what).append('\n'); }

    private interface Step { Object get() throws Exception; }

    private void step(Step what) {
        try {
            say(what.get());
        } catch (Exception e) {
            say(e.getClass().getName() + ": " + e.getMessage());
        }
    }

    public void run() {
        letters();
        step(() -> { Scanner s = new Scanner("12 0x1f 3.5 true  word\nnext line\nlast"); return s.nextInt() + "|" + s.next() + "|" + s.nextDouble() + "|" + s.nextBoolean() + "|" + s.next() + "|" + s.nextLine() + "|" + s.nextLine() + "|" + s.hasNextInt() + "|" + s.next() + "|" + s.hasNext(); });
        step(() -> new Scanner("abc").nextInt());
        step(() -> new Scanner("").next());
        step(() -> { Scanner s = new Scanner("a, b,c ,d").useDelimiter("\\s*,\\s*"); StringBuilder all = new StringBuilder(); while (s.hasNext()) all.append('[').append(s.next()).append(']'); return all; });
        step(() -> new Scanner("ff 77").nextInt(16));
        step(() -> new Scanner("one 1 two 22 three").findInLine("(\\w+) (\\d\\d)"));
        step(() -> new Scanner("1,234,567 8").nextInt());
        step(() -> new Scanner("a1b22c333").findAll("\\d+").map(MatchResult::group).collect(Collectors.toList()));
        step(() -> new Scanner("x y z").tokens().collect(Collectors.toList()));
        step(() -> new Scanner("123456789012345678901234567890 1.5e3").nextBigInteger());

        step(() -> String.format("%5d|%-5d|%05d|%+d|%,d|%(d|%x|%X|%o|%#x", 42, 42, 42, 42, 1234567, -5, 255, 255, 8, 255));
        step(() -> String.format("%.3f|%10.2f|%-10.2f|%e|%g|%a|%,.2f|%(.1f", 3.14159, 2.5, 2.5, 12345.678, 0.00012345, 1.0, 1234567.891, -2.55));
        step(() -> String.format("%s|%10s|%-10s|%.2s|%S|%c|%b|%h|%n%%", "abc", "abc", "abc", "abc", "abc", 'x', null, "hi").replace("\n", "NL"));
        step(() -> String.format("%2$s %1$s %<s %s", "a", "b"));
        step(() -> String.format("%tY-%<tm-%<td %<tH:%<tM:%<tS %<tB %<ta %<tj", new GregorianCalendar(2027, 0, 2, 3, 4, 5)));
        step(() -> String.format("%d", "x"));
        step(() -> String.format("%s %s", "x"));
        step(() -> String.format("%q", "x"));
        step(() -> String.format("%-d", 5));
        step(() -> String.format("%.2d", 5));
        step(() -> String.format("%#s", "x"));
        step(() -> String.format("%+05d %x %s", 7L, (byte) -1, new java.math.BigDecimal("1.10")));

        step(() -> "  two words  ".strip() + "|" + "  two".stripLeading() + "|" + "two  ".stripTrailing() + "|" + " ".isBlank() + "|" + "ab".repeat(3));
        step(() -> "a\nb\r\nc\n".lines().collect(Collectors.toList()));
        step(() -> "a\n  b".indent(2).replace("\n", "$") + " " + "  a\n b".indent(-1).replace("\n", "$"));
        step(() -> "    one\n      two\n    ".stripIndent().replace("\n", "$"));
        step(() -> "a\\tb\\u0041\\101\\n".replace("\\u0041", "").translateEscapes().replace("\n", "$"));
        step(() -> "%s-%d".formatted("x", 3) + " " + "abc".transform(s -> s + s.length()) + " " + "abc".chars().sum() + " " + "a😀".codePoints().count());
        step(() -> String.join("/", Arrays.asList("x", "y")) + " " + "Straße".toUpperCase() + " " + "ΑΣ".toLowerCase() + " " + "a,b,,".split(",").length + " " + "a,b,,".split(",", -1).length);
        step(() -> "petrel".compareToIgnoreCase("PETROL") + " " + "petrel".regionMatches(true, 1, "XETR", 1, 3) + " " + "ab".contentEquals(new StringBuilder("ab")) + " " + "banana".lastIndexOf("an", 2));

        step(() -> Pattern.compile("(?<word>[a-z]+)(?<number>\\d*)").matcher("ab12 cd").results().map(r -> r.group(1) + ":" + r.group(2) + "@" + r.start()).collect(Collectors.toList()));
        step(() -> Pattern.compile("\\d+").matcher("a1b22").replaceAll(r -> "<" + Integer.parseInt(r.group()) * 2 + ">"));
        step(() -> Pattern.compile("\\d+").matcher("a1b22").replaceFirst(r -> "\\$"));
        step(() -> { Matcher m = Pattern.compile("(?<a>x)(?<b>y)?").matcher("zxz"); m.find(); return m.group("a") + m.group("b") + m.start("a") + m.start("b") + m.end("a") + " " + m.hitEnd(); });
        step(() -> { Matcher m = Pattern.compile("x").matcher("zxz"); return m.group(); });
        step(() -> { Matcher m = Pattern.compile("(x)").matcher("x"); m.find(); return m.group(2); });
        step(() -> { Matcher m = Pattern.compile("(x)").matcher("x"); m.find(); return m.group("nope"); });
        step(() -> Pattern.compile("[").matcher("x"));
        step(() -> Stream.of("a1", "1a", "22").filter(Pattern.compile("\\d+").asMatchPredicate()).collect(Collectors.toList()));
        step(() -> Stream.of("a1", "b").filter(Pattern.compile("\\d").asPredicate()).collect(Collectors.toList()));
        step(() -> Pattern.compile("-").splitAsStream("a-b-c").collect(Collectors.toList()));
        step(() -> { Matcher m = Pattern.compile("b+").matcher("abbbcbb"); StringBuilder all = new StringBuilder(); while (m.find()) m.appendReplacement(all, "[$0]"); return m.appendTail(all); });
        step(() -> Pattern.matches("(?i)PETREL|gull", "petrel") + " " + "a.b".replaceAll(Pattern.quote("."), Matcher.quoteReplacement("$")) + " " + "x1y".replaceAll("(?<=x)\\d(?=y)", "_"));
        step(() -> { Matcher m = Pattern.compile("a").matcher("banana"); m.region(2, 5); m.find(); return m.start() + " " + m.regionStart() + " " + m.regionEnd() + " " + m.lookingAt(); });

        step(() -> MessageFormat.format("{0} has {1,number} birds, {2,number,#.##} {3}", "Cliff", 12345, 1.239, null));
        step(() -> new MessageFormat("{0,choice,0#none|1#one|1<many {0}}").format(new Object[] {5}));
        step(() -> MessageFormat.format("it''s '{0}' {0}", 1));
        step(() -> Arrays.toString(new MessageFormat("{0}-{1}").parse("left-right")));
        step(() -> new DecimalFormat("#,##0.00;(#)").format(-1234.5) + " " + new DecimalFormat("00.###E0").format(12345) + " " + new DecimalFormat("0%").format(0.256) + " " + new DecimalFormat("¤#,##0.00").format(3));
        step(() -> new DecimalFormat("#,##0.##").parse("1,234.5x") + " " + NumberFormat.getPercentInstance().format(0.5) + " " + NumberFormat.getCurrencyInstance(Locale.US).format(-3.5));
        step(() -> new ChoiceFormat(new double[] {0, 1, 2}, new String[] {"no", "one", "more"}).format(1.5));
        step(() -> { Collator c = Collator.getInstance(Locale.US); String[] all = {"b", "A", "a", "B", "á"}; Arrays.sort(all, c); return Arrays.toString(all); });
        step(() -> { BreakIterator b = BreakIterator.getWordInstance(Locale.US); b.setText("Hi, two birds."); StringBuilder all = new StringBuilder(); for (int i = b.first(); i != BreakIterator.DONE; i = b.next()) all.append(i).append(' '); return all; });
        step(() -> new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ EEEE", Locale.US).format(new Date(1234567890123L)) + " " + new SimpleDateFormat("d MMM yy h:mm a", Locale.US).parse("2 Jan 27 3:04 PM").getTime());

        step(() -> { GregorianCalendar c = new GregorianCalendar(2027, Calendar.JANUARY, 2); c.setFirstDayOfWeek(Calendar.MONDAY); c.setMinimalDaysInFirstWeek(4); return c.get(Calendar.WEEK_OF_YEAR) + " " + c.getWeekYear() + " " + c.getWeeksInWeekYear() + " " + c.getActualMaximum(Calendar.DAY_OF_MONTH) + " " + c.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.US); });
        step(() -> { Calendar c = new GregorianCalendar(2027, Calendar.JANUARY, 31); c.add(Calendar.MONTH, 1); String a = c.get(Calendar.DAY_OF_MONTH) + "/" + c.get(Calendar.MONTH); c.roll(Calendar.DAY_OF_MONTH, 3); return a + " " + c.get(Calendar.DAY_OF_MONTH) + "/" + c.get(Calendar.MONTH) + " " + c.get(Calendar.DAY_OF_YEAR); });
        step(() -> HexFormat.of().withUpperCase().formatHex(new byte[] {1, -1, 16}) + " " + HexFormat.ofDelimiter(":").formatHex(new byte[] {10, 11}) + " " + Arrays.toString(HexFormat.of().parseHex("0aff")));
        step(() -> { StringTokenizer t = new StringTokenizer("a+b", "+", true); return t.countTokens() + t.nextToken() + t.nextToken() + t.nextToken() + t.hasMoreTokens(); });
        step(() -> Integer.toUnsignedString(-1) + " " + Integer.parseUnsignedInt("4294967295") + " " + Long.toUnsignedString(-1L, 16) + " " + Integer.compareUnsigned(-1, 1) + " " + Long.divideUnsigned(-1, 10) + " " + Integer.parseInt("x12y", 1, 3, 10) + " " + Integer.reverse(1) + " " + Long.toString(-255, 36));
        step(() -> Integer.parseInt("12x"));
        step(() -> Double.parseDouble("x.5") );
        step(() -> Float.toString(1.0e10f) + " " + 1.0e-5 + " " + 100.0 + " " + 1.0e7 + " " + Double.toHexString(0.1) + " " + Float.float16ToFloat((short) 0x3e00) + " " + (0.1f + 0.2f) + " " + Double.MIN_VALUE);
    }

    /** Letters, accents and older charsets of other languages. */
    private void letters() {
        StringBuilder all = new StringBuilder();
        for (int c : "aÉ中ǅʰ٣Ⅷ½ _$«€+^©\u0301\u00a0\ue000🙂𝟙".codePoints().toArray()) {
            all.append(Character.getType(c)).append(Character.isLetter(c) ? "l" : "").append(Character.isLetterOrDigit(c) ? "o" : "").append(Character.isAlphabetic(c) ? "a" : "").append(Character.isJavaIdentifierPart(c) ? "j" : "")
                .append(Character.isIdeographic(c) ? "i" : "").append(Character.digit(c, 10)).append(Character.UnicodeScript.of(c)).append('/').append(Character.UnicodeBlock.of(c)).append(' ');
        }
        say(all);
        for (Normalizer.Form form : Normalizer.Form.values()) say(form + " " + Normalizer.normalize("Ảйgaﬁ①가Ω", form).chars().mapToObj(Integer::toHexString).collect(Collectors.joining(" ")));
        say(Normalizer.normalize("Żółć Ärger čaj", Normalizer.Form.NFD).replaceAll("\\p{InCombiningDiacriticalMarks}+", "") + " " + Normalizer.isNormalized("é", Normalizer.Form.NFC));
        for (String one : new String[] {"\\p{Lu}", "\\p{IsCyrillic}", "\\p{IsAlphabetic}", "\\p{L}", "\\p{Nd}", "\\p{Sc}", "\\p{InGreek}", "\\p{Punct}", "\\P{L}", "\\p{P}", "\\p{javaLowerCase}", "\\p{script=Han}", "\\p{IsEmoji_Presentation}".length() > 0 ? "[\\p{L}&&[^\\p{IsLatin}]]" : ""}) say(one + " " + "aB Дж Ωω 中٣5$€.,-_«🙂".replaceAll(one, "#"));
        try {
            Pattern.compile("\\p{Nope}");
        } catch (PatternSyntaxException e) {
            say(e.getDescription());
        }
        for (String name : "windows-1251 windows-1252 KOI8-R ISO-8859-2 ISO-8859-15 IBM866 GBK GB18030 Big5 Shift_JIS EUC-JP EUC-KR UTF-16 UTF-16LE".split(" ")) {
            java.nio.charset.Charset set = java.nio.charset.Charset.forName(name);
            byte[] bytes = (name.startsWith("GBK") ? "aПрё中ご" : name.equals("Big5") ? "a中" : name.equals("EUC-JP") ? "a中ご" : "aПр€ё中ご가ł").getBytes(set);
            say(set + " " + HexFormat.of().formatHex(bytes) + " " + new String(bytes, set) + " " + set.newEncoder().canEncode('ё'));
        }
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Words all = new Words();
        all.run();
        System.out.print(all);
    }
}
