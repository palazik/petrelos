// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads everything first, and then takes it apart. */
public final class Scanner implements Iterator<String>, Closeable {
    private final String text;
    private int at;
    private Pattern between = Pattern.compile("\\s+");

    public Scanner(String text) {
        this.text = text;
    }

    public Scanner(Readable in) {
        StringBuilder all = new StringBuilder();
        try {
            char[] part = new char[4096];
            for (int n; (n = ((Reader) in).read(part)) >= 0; ) all.append(part, 0, n);
        } catch (IOException e) {
            // What could be read is there.
        }
        text = all.toString();
    }

    public Scanner(InputStream in) {
        this((Readable) new InputStreamReader(in));
    }

    public Scanner(InputStream in, String charset) {
        this((Readable) new InputStreamReader(in, java.nio.charset.Charset.forName(charset)));
    }

    public Scanner(File file) throws java.io.FileNotFoundException {
        this(new java.io.FileInputStream(file));
    }

    public void close() {}
    public Pattern delimiter() { return between; }
    public Scanner useLocale(Locale locale) { return this; }
    public Scanner useDelimiter(String pattern) { return useDelimiter(Pattern.compile(pattern)); }

    public Scanner useDelimiter(Pattern pattern) {
        between = pattern;
        return this;
    }

    /** The start and the end of the next part, or null. */
    private int[] part() {
        Matcher matcher = between.matcher(text);
        int start = at;
        matcher.region(at, text.length());
        if (matcher.lookingAt()) start = matcher.end();
        if (start >= text.length()) return null;
        matcher.region(start, text.length());
        while (matcher.find()) {
            if (matcher.end() > start) return new int[] {start, matcher.start()};
        }
        return new int[] {start, text.length()};
    }

    public boolean hasNext() {
        return part() != null;
    }

    public String next() {
        int[] part = part();
        if (part == null) throw new NoSuchElementException();
        at = part[1];
        return text.substring(part[0], part[1]);
    }

    private String peek() {
        int[] part = part();
        return part == null ? "" : text.substring(part[0], part[1]);
    }

    public boolean hasNextInt() {
        try {
            Integer.parseInt(peek());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public boolean hasNextDouble() {
        try {
            Double.parseDouble(peek());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private InputMismatchException mismatch() {
        if (!hasNext()) throw new NoSuchElementException();
        return new InputMismatchException("For input string: \"" + peek() + "\"");
    }

    public int nextInt() {
        if (!hasNextInt()) throw mismatch();
        return Integer.parseInt(next());
    }

    public double nextDouble() {
        if (!hasNextDouble()) throw mismatch();
        return Double.parseDouble(next());
    }

    public float nextFloat() {
        return (float) nextDouble();
    }

    public long nextLong() {
        try {
            long value = Long.parseLong(peek());
            next();
            return value;
        } catch (NumberFormatException e) {
            throw mismatch();
        }
    }

    public boolean nextBoolean() {
        return Boolean.parseBoolean(next());
    }

    public boolean hasNextLine() {
        return at < text.length();
    }

    public String nextLine() {
        if (at >= text.length()) throw new NoSuchElementException("No line found");
        int end = at;
        while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r') end++;
        String line = text.substring(at, end);
        at = text.startsWith("\r\n", end) ? end + 2 : Math.min(end + 1, text.length());
        return line;
    }
}
