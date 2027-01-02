// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.Closeable;
import java.io.Flushable;
import java.io.IOException;
import java.text.DateFormatSymbols;

/** Text with the marks that `printf` made famous. */
public final class Formatter implements Closeable, Flushable {
    private final Appendable out;
    private final Locale locale;

    public Formatter() {
        this(new StringBuilder(), Locale.getDefault());
    }

    public Formatter(Locale locale) {
        this(new StringBuilder(), locale);
    }

    public Formatter(Appendable out) {
        this(out, Locale.getDefault());
    }

    public Formatter(Appendable out, Locale locale) {
        this.out = out == null ? new StringBuilder() : out;
        this.locale = locale;
    }

    public Appendable out() { return out; }
    public Locale locale() { return locale; }
    private IOException error;
    private boolean closed;
    public IOException ioException() { return error; }
    public String toString() { return out.toString(); }

    public void flush() {
        try {
            if (out instanceof Flushable) ((Flushable) out).flush();
        } catch (IOException e) {
            error = e;
        }
    }

    public void close() {
        closed = true;
        try {
            if (out instanceof Closeable) ((Closeable) out).close();
        } catch (IOException e) {
            error = e;
        }
    }

    public Formatter format(Locale locale, String format, Object... args) {
        return new Formatter(out, locale).format(format, args) == null ? null : this;
    }

    /** One mark: %[argument$][flags][width][.places]conversion. */
    private final class Mark {
        String flags = "";
        int width = -1, places = -1;
        char kind;

        boolean has(char flag) {
            return flags.indexOf(flag) >= 0;
        }

        String pad(String text) {
            if (text.length() >= width) return text;
            StringBuilder padded = new StringBuilder(width);
            if (has('-')) padded.append(text);
            for (int i = text.length(); i < width; i++) padded.append(' ');
            if (!has('-')) padded.append(text);
            return padded.toString();
        }

        /** The sign, zeros and marks between digits for a number that starts with `-` if it is below zero. */
        String number(String digits) {
            boolean below = digits.startsWith("-");
            if (below) digits = digits.substring(1);
            if (has(',')) digits = petrel.Digits.grouped(digits, comma());
            String before = below ? has('(') ? "(" : "-" : has('+') ? "+" : has(' ') ? " " : "";
            String after = below && has('(') ? ")" : "";
            if (has('0')) {
                StringBuilder zeros = new StringBuilder();
                for (int i = before.length() + digits.length() + after.length(); i < width; i++) zeros.append('0');
                digits = zeros + digits;
            }
            return pad(before + digits + after);
        }

        String comma() {
            return java.text.DecimalFormatSymbols.getInstance(locale).petrelGroup();
        }

        String real(double value) {
            if (Double.isNaN(value)) return pad("NaN");
            if (Double.isInfinite(value)) return pad(value > 0 ? has('+') ? "+Infinity" : "Infinity" : has('(') ? "(Infinity)" : "-Infinity");
            int count = places < 0 ? 6 : places;
            String digits;
            char kind = Character.toLowerCase(this.kind);
            if (kind == 'e') {
                digits = petrel.Digits.power(value, count);
            } else if (kind == 'g') {
                if (count == 0) count = 1;
                double size = Math.abs(value);
                if (size != 0 && (size < 1e-4 || size >= Math.pow(10, count))) {
                    digits = petrel.Digits.power(value, count - 1);
                } else {
                    int whole = size == 0 ? 1 : (int) Math.floor(Math.log10(size)) + 1;
                    digits = petrel.Digits.fixed(value, Math.max(0, count - whole), false);
                }
            } else if (kind == 'a') {
                digits = Double.toHexString(value);
            } else {
                digits = petrel.Digits.fixed(value, count, false);
            }
            if (value == 0 && 1 / value < 0 && !digits.startsWith("-")) digits = "-" + digits;
            char point = java.text.DecimalFormatSymbols.getInstance(locale).getDecimalSeparator();
            String text = number(digits);
            if (point == '.') return text;
            int at = text.lastIndexOf('.');
            return at < 0 ? text : text.substring(0, at) + point + text.substring(at + 1);
        }

        IllegalFormatConversionException wrong(Object arg) {
            return new IllegalFormatConversionException(Character.toLowerCase(kind), arg.getClass());
        }

        String whole(Object arg) {
            String digits = arg.toString();
            if (kind == 'd') return number(digits);
            long value = ((Number) arg).longValue();
            int base = kind == 'o' ? 8 : 16;
            String text;
            if (arg instanceof java.math.BigInteger) text = ((java.math.BigInteger) arg).toString(base);
            else if (arg instanceof Long) text = base == 8 ? Long.toOctalString(value) : Long.toHexString(value);
            else {
                int part = (int) value & (arg instanceof Byte ? 0xff : arg instanceof Short ? 0xffff : -1);
                text = base == 8 ? Integer.toOctalString(part) : Integer.toHexString(part);
            }
            if (has('#')) text = (base == 8 ? "0" : "0x") + text;
            while (has('0') && text.length() < width) text = "0" + text;
            return pad(text);
        }

        private void bad(String flags) { for (char flag : flags.toCharArray()) if (has(flag)) throw new FormatFlagsConversionMismatchException(String.valueOf(flag), kind); }

        /** Says what cannot be together. */
        void check() {
            char plain = Character.toLowerCase(kind);
            for (int i = 0; i < flags.length(); i++) if (flags.indexOf(flags.charAt(i), i + 1) >= 0) throw new DuplicateFormatFlagsException(flags);
            if (width < 0 && (has('-') || has('0'))) throw new MissingFormatWidthException("%" + flags + kind);
            if ("dxoct".indexOf(plain) >= 0 && places >= 0) throw new IllegalFormatPrecisionException(places);
            if (has('-') && has('0') || has('+') && has(' ')) throw new IllegalFormatFlagsException(flags);
            if ("bhsct".indexOf(plain) >= 0) bad("+ 0,(");
            if ("bhct".indexOf(plain) >= 0 || "dg".indexOf(plain) >= 0) bad("#");
            if (plain == 'e') bad(",");
            if (plain == 'a') bad("(,");
            if (plain == 'x' || plain == 'o') bad(",");
        }

        String make(Object arg) {
            switch (Character.toLowerCase(kind)) {
                case 'b':
                    return cut(arg == null ? "false" : arg instanceof Boolean ? arg.toString() : "true");
                case 'h':
                    return cut(arg == null ? "null" : Integer.toHexString(arg.hashCode()));
                case 's':
                    if (arg instanceof Formattable) {
                        Formatter inner = new Formatter(locale);
                        ((Formattable) arg).formatTo(inner, has('-') ? 1 : 0, width, places);
                        return inner.toString();
                    }
                    bad("#");
                    return cut(String.valueOf(arg));
            }
            if (arg == null) return cut("null");
            switch (Character.toLowerCase(kind)) {
                case 'c':
                    if (arg instanceof Character) return pad(arg.toString());
                    if (!(arg instanceof Integer || arg instanceof Short || arg instanceof Byte)) throw wrong(arg);
                    return pad(new String(Character.toChars(((Number) arg).intValue())));
                case 'd': case 'x': case 'o':
                    if (!(arg instanceof Integer || arg instanceof Long || arg instanceof Short || arg instanceof Byte
                            || arg instanceof java.math.BigInteger)) throw wrong(arg);
                    return whole(arg);
                case 'e': case 'f': case 'g': case 'a':
                    if (arg instanceof java.math.BigDecimal && kind == 'f') {
                        java.math.BigDecimal exact = (java.math.BigDecimal) arg;
                        return number(exact.setScale(places < 0 ? 6 : places, java.math.RoundingMode.HALF_UP).toPlainString());
                    }
                    if (!(arg instanceof Float || arg instanceof Double || arg instanceof java.math.BigDecimal)) throw wrong(arg);
                    // A single number is meant as it is written, and not as its exact value.
                    return real(arg instanceof Float ? Double.parseDouble(arg.toString()) : ((Number) arg).doubleValue());
            }
            throw new UnknownFormatConversionException(String.valueOf(kind));
        }

        String cut(String text) {
            return pad(places >= 0 && places < text.length() ? text.substring(0, places) : text);
        }
    }

    public Formatter format(String format, Object... args) {
        if (closed) throw new FormatterClosedException();
        StringBuilder text = new StringBuilder();
        int next = 0, last = -1;
        for (int i = 0; i < format.length(); i++) {
            int percent = format.indexOf('%', i);
            if (percent < 0) percent = format.length();
            text.append(format, i, percent);
            i = percent + 1;
            if (percent == format.length()) break;
            Mark mark = new Mark();
            int start = i, chosen = -1;
            while (i < format.length() && Character.isDigit(format.charAt(i))) i++;
            if (i < format.length() && i > start && format.charAt(i) == '$') {
                chosen = Integer.parseInt(format.substring(start, i)) - 1;
                start = ++i;
            } else {
                i = start;
            }
            while (i < format.length() && "-#+ 0,(<".indexOf(format.charAt(i)) >= 0) i++;
            mark.flags = format.substring(start, i);
            start = i;
            while (i < format.length() && Character.isDigit(format.charAt(i))) i++;
            if (i > start) mark.width = size(format.substring(start, i));
            if (i < format.length() && format.charAt(i) == '.') {
                start = ++i;
                while (i < format.length() && Character.isDigit(format.charAt(i))) i++;
                mark.places = size(format.substring(start, i));
            }
            if (i >= format.length()) throw new UnknownFormatConversionException("%");
            mark.kind = format.charAt(i);
            if (mark.kind == 'n') {
                text.append('\n');
                continue;
            }
            if (mark.kind == '%') {
                text.append(mark.pad("%"));
                continue;
            }
            if ("bBhHsScCdxXofeEgGaAtT".indexOf(mark.kind) < 0) {
                throw new UnknownFormatConversionException(String.valueOf(mark.kind));
            }
            mark.check();
            char time = 0;
            if (mark.kind == 't' || mark.kind == 'T') {
                if (++i >= format.length()) throw new UnknownFormatConversionException("t");
                time = format.charAt(i);
            }
            int which = mark.has('<') ? last : chosen >= 0 ? chosen : next++;
            last = which;
            if (which < 0 || args != null && which >= args.length) {
                throw new MissingFormatArgumentException(format.substring(percent, i + 1));
            }
            Object arg = args == null ? null : args[which];
            String made = time == 0 ? mark.make(arg) : mark.cut(arg == null ? "null" : time(arg, time));
            text.append(Character.isUpperCase(mark.kind) ? made.toUpperCase() : made);
        }
        try {
            out.append(text);
        } catch (IOException e) {
            error = e;
        }
        return this;
    }

    private static int size(String digits) {
        return digits.length() > 4 ? 9999 : digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }

    private static String two(int value) {
        return (value < 10 ? "0" : "") + value;
    }

    private String time(Object arg, char part) {
        Calendar at;
        if (arg instanceof Calendar) {
            at = (Calendar) arg;
        } else {
            at = Calendar.getInstance(locale);
            if (arg instanceof Long) at.setTimeInMillis((Long) arg);
            else if (arg instanceof Date) at.setTime((Date) arg);
            else throw new IllegalFormatConversionException(part, arg.getClass());
        }
        DateFormatSymbols names = DateFormatSymbols.getInstance(locale);
        int hour = at.get(Calendar.HOUR_OF_DAY), twelve = (hour + 11) % 12 + 1;
        switch (part) {
            case 'H': return two(hour);
            case 'k': return "" + hour;
            case 'I': return two(twelve);
            case 'l': return "" + twelve;
            case 'M': return two(at.get(Calendar.MINUTE));
            case 'S': return two(at.get(Calendar.SECOND));
            case 'L': return String.format("%03d", at.get(Calendar.MILLISECOND));
            case 'N': return String.format("%09d", at.get(Calendar.MILLISECOND) * 1000000);
            case 'p': return names.getAmPmStrings()[at.get(Calendar.AM_PM)].toLowerCase();
            case 'z': return TimeZone.text(at.getTimeZone().getOffset(at.getTimeInMillis()) / 60000, false);
            case 'Z': return at.getTimeZone().getID();
            case 's': return "" + at.getTimeInMillis() / 1000;
            case 'Q': return "" + at.getTimeInMillis();
            case 'B': return names.getMonths()[at.get(Calendar.MONTH)];
            case 'b': case 'h': return names.getShortMonths()[at.get(Calendar.MONTH)];
            case 'A': return names.getWeekdays()[at.get(Calendar.DAY_OF_WEEK)];
            case 'a': return names.getShortWeekdays()[at.get(Calendar.DAY_OF_WEEK)];
            case 'C': return two(at.get(Calendar.YEAR) / 100);
            case 'Y': return String.format("%04d", at.get(Calendar.YEAR));
            case 'y': return two(at.get(Calendar.YEAR) % 100);
            case 'j': return String.format("%03d", at.get(Calendar.DAY_OF_YEAR));
            case 'm': return two(at.get(Calendar.MONTH) + 1);
            case 'd': return two(at.get(Calendar.DATE));
            case 'e': return "" + at.get(Calendar.DATE);
            case 'R': return time(at, 'H') + ":" + time(at, 'M');
            case 'T': return time(at, 'R') + ":" + time(at, 'S');
            case 'r': return time(at, 'I') + ":" + time(at, 'M') + ":" + time(at, 'S') + " " + time(at, 'p').toUpperCase();
            case 'D': return time(at, 'm') + "/" + time(at, 'd') + "/" + time(at, 'y');
            case 'F': return time(at, 'Y') + "-" + time(at, 'm') + "-" + time(at, 'd');
            case 'c': return time(at, 'a') + " " + time(at, 'b') + " " + time(at, 'd') + " " + time(at, 'T') + " " + time(at, 'Z') + " " + time(at, 'Y');
        }
        throw new UnknownFormatConversionException("t" + part);
    }
    private static Appendable to(java.io.OutputStream out, java.nio.charset.Charset charset) { return new java.io.BufferedWriter(new java.io.OutputStreamWriter(out, charset)); }

    private static java.nio.charset.Charset named(String charset) throws java.io.UnsupportedEncodingException {
        try {
            return java.nio.charset.Charset.forName(Objects.requireNonNull(charset, "charsetName"));
        } catch (java.nio.charset.IllegalCharsetNameException | java.nio.charset.UnsupportedCharsetException e) {
            throw new java.io.UnsupportedEncodingException(charset);
        }
    }

    private static final java.nio.charset.Charset USUAL = java.nio.charset.Charset.defaultCharset();
    private static Locale usual() { return Locale.getDefault(Locale.Category.FORMAT); }
    public Formatter(String path) throws java.io.FileNotFoundException { this(new java.io.File(path)); }
    public Formatter(String path, String charset) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException { this(path, charset, usual()); }
    public Formatter(String path, String charset, Locale locale) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException { this(new java.io.File(path), charset, locale); }
    public Formatter(String path, java.nio.charset.Charset charset, Locale locale) throws java.io.IOException { this(new java.io.File(path), charset, locale); }
    public Formatter(java.io.File file) throws java.io.FileNotFoundException { this(to(new java.io.FileOutputStream(file), USUAL), usual()); }
    public Formatter(java.io.File file, String charset) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException { this(file, charset, usual()); }
    public Formatter(java.io.File file, String charset, Locale locale) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException { this(named(charset), file, locale); }
    private Formatter(java.nio.charset.Charset charset, java.io.File file, Locale locale) throws java.io.FileNotFoundException { this(to(new java.io.FileOutputStream(file), charset), locale); }
    public Formatter(java.io.File file, java.nio.charset.Charset charset, Locale locale) throws java.io.IOException { this(Objects.requireNonNull(charset, "charset"), file, locale); }
    public Formatter(java.io.OutputStream out, java.nio.charset.Charset charset, Locale locale) { this(to(out, Objects.requireNonNull(charset, "charset")), locale); }
    public Formatter(java.io.PrintStream out) { this((Appendable) Objects.requireNonNull(out)); }
    public Formatter(java.io.OutputStream out) { this((Appendable) new java.io.BufferedWriter(new java.io.OutputStreamWriter(out))); }
    public Formatter(java.io.OutputStream out, String charset) throws java.io.UnsupportedEncodingException { this((Appendable) new java.io.BufferedWriter(new java.io.OutputStreamWriter(out, charset))); }
    public Formatter(java.io.OutputStream out, String charset, Locale locale) throws java.io.UnsupportedEncodingException { this(new java.io.BufferedWriter(new java.io.OutputStreamWriter(out, charset)), locale); }
}
