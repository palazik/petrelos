// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.io.Closeable;
import java.io.IOException;
import java.io.Writer;

public final class JsonWriter implements Closeable {
    private final Writer out;
    private int[] stack = new int[16];
    private int depth;
    private String indent, name;
    private boolean lenient, first = true;

    public JsonWriter(Writer out) {
        if (out == null) throw new NullPointerException("out == null");
        this.out = out;
    }

    public void setIndent(String indent) { this.indent = indent.isEmpty() ? null : indent; }
    public void setLenient(boolean on) { lenient = on; }
    public boolean isLenient() { return lenient; }

    private void line() throws IOException {
        if (indent == null) return;
        out.write('\n');
        for (int i = 0; i < depth; i++) out.write(indent);
    }

    /** What is between this value and the one before. */
    private void before(boolean isName) throws IOException {
        if (depth == 0) {
            if (!first && !lenient) throw new IllegalStateException("JSON must have only one top-level value.");
            first = false;
            return;
        }
        boolean object = (stack[depth - 1] & 1) != 0;
        if (object && !isName) {
            if (name == null) throw new IllegalStateException("Nesting problem.");
            before(true);
            string(name);
            out.write(indent == null ? ":" : ": ");
            name = null;
            return;
        }
        if ((stack[depth - 1] & 2) != 0) out.write(',');
        stack[depth - 1] |= 2;
        line();
    }

    private JsonWriter open(int kind, char sign) throws IOException {
        before(false);
        if (depth == stack.length) stack = java.util.Arrays.copyOf(stack, depth * 2);
        stack[depth++] = kind;
        out.write(sign);
        return this;
    }

    private JsonWriter shut(int kind, char sign) throws IOException {
        if (depth == 0 || (stack[depth - 1] & 1) != kind || name != null) throw new IllegalStateException("Nesting problem.");
        depth--;
        if ((stack[depth] & 2) != 0) line();
        out.write(sign);
        return this;
    }

    public JsonWriter beginArray() throws IOException { return open(0, '['); }
    public JsonWriter endArray() throws IOException { return shut(0, ']'); }
    public JsonWriter beginObject() throws IOException { return open(1, '{'); }
    public JsonWriter endObject() throws IOException { return shut(1, '}'); }

    public JsonWriter name(String name) throws IOException {
        if (name == null) throw new NullPointerException("name == null");
        this.name = name;
        return this;
    }

    private void string(String text) throws IOException {
        out.write('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"': case '\\': out.write('\\'); out.write(c); break;
                case '\t': out.write("\\t"); break;
                case '\b': out.write("\\b"); break;
                case '\n': out.write("\\n"); break;
                case '\r': out.write("\\r"); break;
                case '\f': out.write("\\f"); break;
                default:
                    if (c < 32 || c == 0x2028 || c == 0x2029) {
                        String hex = Integer.toHexString(c);
                        out.write("\\u0000".substring(0, 6 - hex.length()) + hex);
                    } else {
                        out.write(c);
                    }
            }
        }
        out.write('"');
    }

    private JsonWriter raw(String text) throws IOException { before(false); out.write(text); return this; }
    public JsonWriter value(String text) throws IOException { if (text == null) return nullValue(); before(false); string(text); return this; }
    public JsonWriter nullValue() throws IOException { return raw("null"); }
    public JsonWriter value(boolean on) throws IOException { return raw(on ? "true" : "false"); }
    public JsonWriter value(long number) throws IOException { return raw(Long.toString(number)); }

    public JsonWriter value(double number) throws IOException {
        if (!lenient && (Double.isNaN(number) || Double.isInfinite(number))) throw new IllegalArgumentException("Numeric values must be finite, but was " + number);
        return raw(Double.toString(number));
    }

    public JsonWriter value(Number number) throws IOException { return number == null ? nullValue() : raw(number.toString()); }
    public void flush() throws IOException { out.flush(); }

    public void close() throws IOException {
        out.close();
        if (depth > 0) throw new IOException("Incomplete document");
    }
}
