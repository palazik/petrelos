// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public abstract class Writer implements Appendable, Closeable, Flushable {
    protected Object lock;

    protected Writer() {
        lock = this;
    }

    protected Writer(Object lock) {
        this.lock = lock;
    }

    public abstract void write(char[] text, int start, int count) throws IOException;
    public abstract void flush() throws IOException;
    public abstract void close() throws IOException;
    public void write(int c) throws IOException { write(new char[] {(char) c}, 0, 1); }
    public void write(char[] text) throws IOException { write(text, 0, text.length); }
    public void write(String text) throws IOException { write(text, 0, text.length()); }

    public void write(String text, int start, int count) throws IOException {
        char[] part = new char[count];
        text.getChars(start, start + count, part, 0);
        write(part, 0, count);
    }

    public Writer append(CharSequence text) throws IOException {
        write(String.valueOf(text));
        return this;
    }

    public Writer append(CharSequence text, int start, int end) throws IOException {
        return append(text == null ? "null".substring(start, end) : text.subSequence(start, end));
    }

    public Writer append(char c) throws IOException {
        write(c);
        return this;
    }
    public static Writer nullWriter() {
        return new Writer() {
            public void write(char[] text, int at, int length) {}
            public void flush() {}
            public void close() {}
        };
    }
}
