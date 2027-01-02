// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.channels.ReadableByteChannel;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads only as much as it needs to be sure, so that it can read from something that goes on. */
public final class Scanner implements Iterator<String>, Closeable {
    private static final Pattern SPACE = Pattern.compile("\\p{javaWhitespace}+");
    private static final Pattern YES_NO = Pattern.compile("true|false", Pattern.CASE_INSENSITIVE);

    private final Readable in;
    private final StringBuilder text = new StringBuilder();
    private final java.nio.CharBuffer part = java.nio.CharBuffer.allocate(1024);
    private int at, radix = 10;
    private boolean ended, closed;
    private IOException trouble;
    private Pattern between = SPACE;
    private Locale locale = Locale.getDefault(Locale.Category.FORMAT);
    private MatchResult last;

    public Scanner(Readable in) { this.in = Objects.requireNonNull(in, "source"); }

    public Scanner(String text) {
        in = null;
        this.text.append(Objects.requireNonNull(text, "source"));
        ended = true;
    }

    private static Charset named(String name) {
        Objects.requireNonNull(name, "charsetName");
        try {
            return Charset.forName(name);
        } catch (java.nio.charset.IllegalCharsetNameException | java.nio.charset.UnsupportedCharsetException e) {
            throw new IllegalArgumentException(e);
        }
    }

    public Scanner(InputStream in) { this(new InputStreamReader(in)); }
    public Scanner(InputStream in, String charset) { this(in, named(charset)); }
    public Scanner(InputStream in, Charset charset) { this(new InputStreamReader(Objects.requireNonNull(in, "source"), charset)); }
    public Scanner(File file) throws java.io.FileNotFoundException { this(new java.io.FileInputStream(file)); }
    public Scanner(File file, String charset) throws java.io.FileNotFoundException { this(new java.io.FileInputStream(file), charset); }
    public Scanner(File file, Charset charset) throws IOException { this(new java.io.FileInputStream(file), charset); }
    public Scanner(Path path) throws IOException { this(java.nio.file.Files.newInputStream(path)); }
    public Scanner(Path path, String charset) throws IOException { this(java.nio.file.Files.newInputStream(path), charset); }
    public Scanner(Path path, Charset charset) throws IOException { this(java.nio.file.Files.newInputStream(path), charset); }
    public Scanner(ReadableByteChannel in) { this(java.nio.channels.Channels.newInputStream(in)); }
    public Scanner(ReadableByteChannel in, String charset) { this(java.nio.channels.Channels.newInputStream(in), charset); }
    public Scanner(ReadableByteChannel in, Charset charset) { this(java.nio.channels.Channels.newInputStream(in), charset); }

    public void close() {
        if (closed) return;
        closed = true;
        ended = true;
        if (!(in instanceof Closeable)) return;
        try {
            ((Closeable) in).close();
        } catch (IOException e) {
            trouble = e;
        }
    }

    public IOException ioException() { return trouble; }
    public Pattern delimiter() { return between; }
    public Scanner useDelimiter(String pattern) { return useDelimiter(Pattern.compile(pattern)); }
    public Scanner useDelimiter(Pattern pattern) { between = Objects.requireNonNull(pattern); return this; }
    public Locale locale() { return locale; }
    public Scanner useLocale(Locale locale) { this.locale = Objects.requireNonNull(locale); return this; }
    public int radix() { return radix; }

    public Scanner useRadix(int radix) {
        if (radix < Character.MIN_RADIX || radix > Character.MAX_RADIX) throw new IllegalArgumentException("radix:" + radix);
        this.radix = radix;
        return this;
    }

    public Scanner reset() {
        between = SPACE;
        locale = Locale.getDefault(Locale.Category.FORMAT);
        radix = 10;
        return this;
    }

    public MatchResult match() {
        if (last == null) throw new IllegalStateException("No match result available");
        return last;
    }

    private void open() { if (closed) throw new IllegalStateException("Scanner closed"); }

    /** Reads some more. False if there is nothing more. */
    private boolean more() {
        if (ended) return false;
        if (at > 4096 && at > text.length() / 2) {
            text.delete(0, at);
            at = 0;
        }
        try {
            part.clear();
            int count = in.read(part);
            if (count >= 0) {
                part.flip();
                text.append(part);
                return true;
            }
        } catch (IOException e) {
            trouble = e;
        }
        ended = true;
        return false;
    }

    /** The start and the end of the next part behind `from`, or null. */
    private int[] part(boolean skips) {
        while (true) {
            Matcher matcher = between.matcher(text);
            int start = at;
            matcher.region(at, text.length());
            if (skips && matcher.lookingAt()) {
                start = matcher.end();
                if (start == text.length() && more()) continue;
            }
            if (start >= text.length()) {
                if (more()) continue;
                return null;
            }
            matcher.region(start, text.length());
            int end = -1;
            while (matcher.find()) {
                if (matcher.end() > start) {
                    end = matcher.start();
                    // What ends at the edge could go on.
                    if (matcher.end() == text.length() && !ended) end = -2;
                    break;
                }
            }
            if (end >= 0) return new int[] {start, end};
            if (more()) continue;
            if (end == -2) continue;
            return new int[] {start, text.length()};
        }
    }

    private String peek() {
        open();
        int[] part = part(true);
        return part == null ? null : text.substring(part[0], part[1]);
    }

    public boolean hasNext() { return peek() != null; }

    private static final Pattern ALL = Pattern.compile("(?s).*");

    public String next() {
        open();
        int[] part = part(true);
        last = null;
        if (part == null) throw new NoSuchElementException();
        return take(part, ALL);
    }

    private String take(int[] part, Pattern pattern) {
        Matcher matcher = pattern.matcher(text);
        matcher.region(part[0], part[1]);
        if (!matcher.matches()) throw new InputMismatchException();
        last = matcher.toMatchResult();
        at = part[1];
        return text.substring(part[0], part[1]);
    }

    public boolean hasNext(String pattern) { return hasNext(Pattern.compile(pattern)); }
    public boolean hasNext(Pattern pattern) { String next = peek(); return next != null && pattern.matcher(next).matches(); }
    public String next(String pattern) { return next(Pattern.compile(pattern)); }

    public String next(Pattern pattern) {
        open();
        int[] part = part(true);
        if (part == null) throw new NoSuchElementException();
        return take(part, pattern);
    }

    /** Where the line ends that begins here, and where the next one begins. Null if there is none. */
    private int[] line() {
        for (int i = at; ; i++) {
            while (i >= text.length()) {
                int before = at;
                if (!more()) return text.length() > at ? new int[] {text.length(), text.length()} : null;
                i -= before - at;
            }
            char c = text.charAt(i);
            if (c == '\r') {
                int before = at;
                if (i + 1 >= text.length()) more();
                i -= before - at;
                return new int[] {i, i + 1 < text.length() && text.charAt(i + 1) == '\n' ? i + 2 : i + 1};
            }
            if (c == '\n' || c == '\u2028' || c == '\u2029' || c == '\u0085') return new int[] {i, i + 1};
        }
    }

    public boolean hasNextLine() { open(); return line() != null; }

    public String nextLine() {
        open();
        int[] line = line();
        last = null;
        if (line == null) throw new NoSuchElementException("No line found");
        String out = text.substring(at, line[0]);
        at = line[1];
        return out;
    }

    public String findInLine(String pattern) { return findInLine(Pattern.compile(pattern)); }

    public String findInLine(Pattern pattern) {
        open();
        int[] line = line();
        last = null;
        return line == null ? null : find(pattern, line[0], false);
    }

    private String find(Pattern pattern, int end, boolean here) {
        Matcher matcher = pattern.matcher(text);
        matcher.region(at, end);
        if (!(here ? matcher.lookingAt() : matcher.find())) return null;
        last = matcher.toMatchResult();
        at = matcher.end();
        return matcher.group();
    }

    public String findWithinHorizon(String pattern, int far) { return findWithinHorizon(Pattern.compile(pattern), far); }

    public String findWithinHorizon(Pattern pattern, int far) {
        open();
        Objects.requireNonNull(pattern);
        if (far < 0) throw new IllegalArgumentException("horizon < 0");
        last = null;
        while ((far == 0 || text.length() - at < far) && more()) { }
        return find(pattern, far == 0 ? text.length() : Math.min(text.length(), at + far), false);
    }

    public Scanner skip(String pattern) { return skip(Pattern.compile(pattern)); }

    public Scanner skip(Pattern pattern) {
        open();
        last = null;
        Matcher matcher = pattern.matcher(text);
        do {
            matcher = pattern.matcher(text);
            matcher.region(at, text.length());
        } while ((!matcher.lookingAt() || matcher.end() == text.length()) && more());
        if (find(pattern, text.length(), true) == null) throw new NoSuchElementException();
        return this;
    }

    public java.util.stream.Stream<String> tokens() {
        open();
        List<String> out = new ArrayList<>();
        while (hasNext()) out.add(next());
        return out.stream();
    }

    /** A number as people write it at that place, as Java wants it. Null if it is none. */
    private String number(String word, boolean whole) {
        if (word == null) return null;
        java.text.DecimalFormatSymbols signs = java.text.DecimalFormatSymbols.getInstance(locale);
        char group = signs.getGroupingSeparator(), point = signs.getDecimalSeparator();
        StringBuilder out = new StringBuilder();
        int i = 0, since = -1, digits = 0;
        if (word.startsWith("-") || word.startsWith("+")) {
            if (word.charAt(0) == '-') out.append('-');
            i = 1;
        }
        boolean fine = true, grouped = false, broken = false;
        for (; i < word.length(); i++) {
            char c = word.charAt(i);
            int value = Character.digit(c, radix);
            if (value >= 0 && !(broken && radix == 10 && (c == 'e' || c == 'E'))) {
                out.append(Character.forDigit(value, radix));
                digits++;
                if (since >= 0) since++;
            } else if (c == group && !broken) {
                if (since >= 0 ? since != 3 : digits == 0 || digits > 3) return null;
                since = 0;
                grouped = true;
            } else if (c == point && !whole && !broken) {
                if (grouped && since != 3) return null;
                since = -1;
                grouped = false;
                broken = true;
                out.append('.');
            } else if ((c == 'e' || c == 'E') && !whole && digits > 0) {
                String power = word.substring(i + 1);
                if (!power.matches("[+-]?[0-9]+")) return null;
                out.append('e').append(power);
                break;
            } else {
                return null;
            }
        }
        if (grouped && since != 3) return null;
        return digits > 0 ? out.toString() : null;
    }

    private interface Reading<T> { T of(String text); }

    private <T> T value(int radix, boolean whole, Reading<T> how) {
        int old = this.radix;
        if (radix < Character.MIN_RADIX || radix > Character.MAX_RADIX) throw new IllegalArgumentException("radix:" + radix);
        this.radix = radix;
        try {
            String word = peek();
            if (!whole && word != null && !closed) {
                String bare = word.startsWith("-") || word.startsWith("+") ? word.substring(1) : word;
                if (bare.equals("NaN") || bare.equals("Infinity")) return how.of(word);
            }
            String number = number(word, whole);
            return number == null ? null : how.of(number);
        } catch (NumberFormatException e) {
            return null;
        } finally {
            this.radix = old;
        }
    }

    private <T> T next(int radix, boolean whole, Reading<T> how) {
        T out = value(radix, whole, how);
        String word = peek();
        if (word == null) throw new NoSuchElementException();
        // Java only says more about a number that is too large.
        if (out == null) throw whole && word.matches("[-+]?\\d+") ? new InputMismatchException("For input string: \"" + word + "\"" + (radix != 10 ? " under radix " + radix : "")) : new InputMismatchException();
        next();
        return out;
    }

    public boolean hasNextBoolean() { return hasNext(YES_NO); }
    public boolean nextBoolean() { return Boolean.parseBoolean(next(YES_NO)); }
    public boolean hasNextByte() { return hasNextByte(radix); }
    public boolean hasNextByte(int radix) { return value(radix, true, s -> Byte.parseByte(s, radix)) != null; }
    public byte nextByte() { return nextByte(radix); }
    public byte nextByte(int radix) { return next(radix, true, s -> Byte.parseByte(s, radix)); }
    public boolean hasNextShort() { return hasNextShort(radix); }
    public boolean hasNextShort(int radix) { return value(radix, true, s -> Short.parseShort(s, radix)) != null; }
    public short nextShort() { return nextShort(radix); }
    public short nextShort(int radix) { return next(radix, true, s -> Short.parseShort(s, radix)); }
    public boolean hasNextInt() { return hasNextInt(radix); }
    public boolean hasNextInt(int radix) { return value(radix, true, s -> Integer.parseInt(s, radix)) != null; }
    public int nextInt() { return nextInt(radix); }
    public int nextInt(int radix) { return next(radix, true, s -> Integer.parseInt(s, radix)); }
    public boolean hasNextLong() { return hasNextLong(radix); }
    public boolean hasNextLong(int radix) { return value(radix, true, s -> Long.parseLong(s, radix)) != null; }
    public long nextLong() { return nextLong(radix); }
    public long nextLong(int radix) { return next(radix, true, s -> Long.parseLong(s, radix)); }
    public boolean hasNextFloat() { return value(10, false, Float::parseFloat) != null; }
    public float nextFloat() { return next(10, false, Float::parseFloat); }
    public boolean hasNextDouble() { return value(10, false, Double::parseDouble) != null; }
    public double nextDouble() { return next(10, false, Double::parseDouble); }
    public boolean hasNextBigInteger() { return hasNextBigInteger(radix); }
    public boolean hasNextBigInteger(int radix) { return value(radix, true, s -> new BigInteger(s, radix)) != null; }
    public BigInteger nextBigInteger() { return nextBigInteger(radix); }
    public BigInteger nextBigInteger(int radix) { return next(radix, true, s -> new BigInteger(s, radix)); }
    public boolean hasNextBigDecimal() { return value(10, false, BigDecimal::new) != null; }
    public BigDecimal nextBigDecimal() { return next(10, false, BigDecimal::new); }
    public void remove() { throw new UnsupportedOperationException(); }
    public String toString() { return "java.util.Scanner[position=" + at + "]"; }
    public java.util.stream.Stream<java.util.regex.MatchResult> findAll(String pattern) { return findAll(Pattern.compile(pattern)); }

    public java.util.stream.Stream<java.util.regex.MatchResult> findAll(Pattern pattern) {
        Objects.requireNonNull(pattern);
        java.util.ArrayList<java.util.regex.MatchResult> all = new java.util.ArrayList<>();
        while (findWithinHorizon(pattern, 0) != null) all.add(match());
        return all.stream();
    }
}
