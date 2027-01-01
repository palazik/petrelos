// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class PrintStream extends FilterOutputStream implements Appendable {
    private boolean trouble;

    public PrintStream(OutputStream out) {
        super(out);
    }

    public PrintStream(OutputStream out, boolean flush) {
        super(out);
    }

    public PrintStream(OutputStream out, boolean flush, String charset) {
        super(out);
    }

    public PrintStream(File file) throws FileNotFoundException {
        super(new FileOutputStream(file));
    }

    public boolean checkError() { return trouble; }

    public void write(int value) {
        try {
            out.write(value);
        } catch (IOException e) {
            trouble = true;
        }
    }

    public void write(byte[] bytes, int start, int count) {
        try {
            out.write(bytes, start, count);
        } catch (IOException e) {
            trouble = true;
        }
    }

    public void flush() {
        try {
            out.flush();
        } catch (IOException e) {
            trouble = true;
        }
    }

    public void close() {
        try {
            super.close();
        } catch (IOException e) {
            trouble = true;
        }
    }

    public void print(String text) {
        byte[] bytes = String.valueOf(text).getBytes();
        write(bytes, 0, bytes.length);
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
    public PrintStream printf(String format, Object... args) { return format(format, args); }
    public PrintStream printf(java.util.Locale locale, String format, Object... args) { return format(locale, format, args); }

    public PrintStream format(String format, Object... args) {
        print(String.format(format, args));
        return this;
    }

    public PrintStream format(java.util.Locale locale, String format, Object... args) {
        print(String.format(locale, format, args));
        return this;
    }

    public PrintStream append(CharSequence text) {
        print(String.valueOf(text));
        return this;
    }

    public PrintStream append(CharSequence text, int start, int end) {
        return append(text.subSequence(start, end));
    }

    public PrintStream append(char c) {
        print(c);
        return this;
    }
}
