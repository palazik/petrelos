// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class PrintWriter extends Writer {
    protected Writer out;
    private boolean trouble;
    private final boolean flush;

    public PrintWriter(Writer out) {
        this(out, false);
    }

    public PrintWriter(Writer out, boolean flush) {
        this.out = out;
        this.flush = flush;
    }

    public PrintWriter(OutputStream out) {
        this(new OutputStreamWriter(out), false);
    }

    public PrintWriter(OutputStream out, boolean flush) {
        this(new OutputStreamWriter(out), flush);
    }

    public PrintWriter(File file) throws FileNotFoundException {
        this(new FileOutputStream(file));
    }

    public PrintWriter(String path) throws FileNotFoundException {
        this(new FileOutputStream(path));
    }

    public boolean checkError() {
        flush();
        return trouble;
    }

    public void write(int c) { print((char) c); }
    public void write(char[] text) { print(text); }
    public void write(char[] text, int start, int count) { print(new String(text, start, count)); }
    public void write(String text) { print(text); }
    public void write(String text, int start, int count) { print(text.substring(start, start + count)); }

    public void flush() {
        try {
            out.flush();
        } catch (IOException e) {
            trouble = true;
        }
    }

    public void close() {
        try {
            out.close();
        } catch (IOException e) {
            trouble = true;
        }
    }

    public void print(String text) {
        try {
            out.write(String.valueOf(text));
        } catch (IOException e) {
            trouble = true;
        }
        if (flush) flush();
    }

    public void print(boolean value) { print(String.valueOf(value)); }
    public void print(char value) { print(String.valueOf(value)); }
    public void print(int value) { print(String.valueOf(value)); }
    public void print(long value) { print(String.valueOf(value)); }
    public void print(float value) { print(String.valueOf(value)); }
    public void print(double value) { print(String.valueOf(value)); }
    public void print(Object value) { print(String.valueOf(value)); }
    public void print(char[] value) { print(new String(value)); }
    public void println() { print("\n"); }
    public void println(boolean value) { print(String.valueOf(value) + "\n"); }
    public void println(char value) { print(String.valueOf(value) + "\n"); }
    public void println(int value) { print(String.valueOf(value) + "\n"); }
    public void println(long value) { print(String.valueOf(value) + "\n"); }
    public void println(float value) { print(String.valueOf(value) + "\n"); }
    public void println(double value) { print(String.valueOf(value) + "\n"); }
    public void println(Object value) { print(String.valueOf(value) + "\n"); }
    public void println(String value) { print(String.valueOf(value) + "\n"); }
    public void println(char[] value) { print(new String(value) + "\n"); }
    public PrintWriter printf(String format, Object... args) { return format(format, args); }
    public PrintWriter printf(java.util.Locale locale, String format, Object... args) { return format(locale, format, args); }

    public PrintWriter format(String format, Object... args) {
        print(String.format(format, args));
        return this;
    }

    public PrintWriter format(java.util.Locale locale, String format, Object... args) {
        print(String.format(locale, format, args));
        return this;
    }

    public PrintWriter append(CharSequence text) {
        print(String.valueOf(text));
        return this;
    }

    public PrintWriter append(CharSequence text, int start, int end) {
        return append(text.subSequence(start, end));
    }

    public PrintWriter append(char c) {
        print(c);
        return this;
    }
}
