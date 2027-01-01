// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.Reader;

/** Reads JSON one token after the other. */
public final class JsonReader implements Closeable {
    private static final int EMPTY = 0, LIST = 1, OBJECT = 2, NAMED = 3;
    private final Reader in;
    private final char[] buffer = new char[1024];
    private int at, end, depth, line = 1, column = 1;
    private int[] stack = new int[16];
    private int[] counts = new int[16];
    private boolean lenient, closed;
    private JsonToken next;
    private String text;
    private boolean quoted;

    public JsonReader(Reader in) {
        if (in == null) throw new NullPointerException("in == null");
        this.in = in;
    }

    public void setLenient(boolean on) { lenient = on; }
    public boolean isLenient() { return lenient; }

    private int read() throws IOException {
        if (at == end) {
            end = Math.max(0, in.read(buffer, 0, buffer.length));
            at = 0;
            if (end == 0) return -1;
        }
        char c = buffer[at++];
        if (c == '\n') {
            line++;
            column = 1;
        } else {
            column++;
        }
        return c;
    }

    private void back() { at--; }

    private int skip() throws IOException {
        for (;;) {
            int c = read();
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == 0xfeff) continue;
            if (!lenient || c != '/' && c != '#') return c;
            int after = c == '#' ? '/' : read();
            if (after == '/') {
                while (c != '\n' && c != -1) c = read();
            } else if (after == '*') {
                int before = 0;
                while ((c = read()) != -1 && !(before == '*' && c == '/')) before = c;
            } else {
                throw bad("Expected a comment");
            }
        }
    }

    private MalformedJsonException bad(String what) { return new MalformedJsonException(what + " at line " + line + " column " + column + " path " + getPath()); }

    public String getPath() {
        StringBuilder out = new StringBuilder("$");
        for (int i = 0; i < depth; i++) out.append(stack[i] == LIST ? "[" + Math.max(0, counts[i] - 1) + "]" : ".");
        return out.toString();
    }

    public JsonToken peek() throws IOException {
        if (next != null) return next;
        if (closed) throw new IllegalStateException("JsonReader is closed");
        int c = skip();
        if (depth == 0) {
            if (c == -1) return next = JsonToken.END_DOCUMENT;
            if (counts[0]++ > 0 && !lenient) throw bad("Use JsonReader.setLenient(true) to accept malformed JSON");
            return value(c);
        }
        int kind = stack[depth - 1];
        if (c == -1) throw new EOFException("End of input at line " + line + " column " + column);
        if (kind == LIST) {
            if (counts[depth - 1] > 0) {
                if (c == ']') return next = JsonToken.END_ARRAY;
                if (c != ',' && !(lenient && c == ';')) throw bad("Unterminated array");
                c = skip();
            }
            if (c == ']') return next = JsonToken.END_ARRAY;
            counts[depth - 1]++;
            return value(c);
        }
        if (kind == OBJECT) {
            if (counts[depth - 1] > 0) {
                if (c == '}') return next = JsonToken.END_OBJECT;
                if (c != ',' && !(lenient && c == ';')) throw bad("Unterminated object");
                c = skip();
            }
            if (c == '}') return next = JsonToken.END_OBJECT;
            counts[depth - 1]++;
            if (c == '"' || lenient && c == '\'') {
                text = string((char) c);
            } else {
                if (!lenient) throw bad("Expected name");
                back();
                text = word();
            }
            stack[depth - 1] = NAMED;
            return next = JsonToken.NAME;
        }
        // After a name.
        if (c != ':' && !(lenient && c == '=')) throw bad("Expected ':'");
        stack[depth - 1] = OBJECT;
        return value(skip());
    }

    private JsonToken value(int c) throws IOException {
        if (c == '[') return next = JsonToken.BEGIN_ARRAY;
        if (c == '{') return next = JsonToken.BEGIN_OBJECT;
        if (c == '"' || lenient && c == '\'') {
            text = string((char) c);
            quoted = true;
            return next = JsonToken.STRING;
        }
        if (c == -1) throw new EOFException("End of input");
        back();
        text = word();
        quoted = false;
        if (text.isEmpty()) throw bad("Expected value");
        if (text.equalsIgnoreCase("null")) return next = JsonToken.NULL;
        if (text.equalsIgnoreCase("true") || text.equalsIgnoreCase("false")) return next = JsonToken.BOOLEAN;
        char first = text.charAt(0);
        if (first == '-' || first >= '0' && first <= '9') {
            try {
                Double.parseDouble(text);
                return next = JsonToken.NUMBER;
            } catch (NumberFormatException e) {
                // Then it is a word.
            }
        }
        if (!lenient) throw bad("Use JsonReader.setLenient(true) to accept malformed JSON");
        quoted = true;
        return next = JsonToken.STRING;
    }

    private String word() throws IOException {
        StringBuilder out = new StringBuilder();
        for (;;) {
            int c = read();
            if (c == -1) break;
            if ("{}[]:,;=\\/# \t\r\n\f\"".indexOf(c) >= 0) {
                back();
                break;
            }
            out.append((char) c);
        }
        return out.toString();
    }

    private String string(char quote) throws IOException {
        StringBuilder out = new StringBuilder();
        for (;;) {
            int c = read();
            if (c == -1) throw bad("Unterminated string");
            if (c == quote) return out.toString();
            if (c != '\\') {
                out.append((char) c);
                continue;
            }
            c = read();
            switch (c) {
                case 'n': out.append('\n'); break;
                case 't': out.append('\t'); break;
                case 'r': out.append('\r'); break;
                case 'b': out.append('\b'); break;
                case 'f': out.append('\f'); break;
                case 'u':
                    int code = 0;
                    for (int i = 0; i < 4; i++) {
                        int digit = Character.digit((char) read(), 16);
                        if (digit < 0) throw bad("Bad escape");
                        code = code * 16 + digit;
                    }
                    out.append((char) code);
                    break;
                case -1: throw bad("Unterminated escape sequence");
                default: out.append((char) c);
            }
        }
    }

    private void expect(JsonToken wanted) throws IOException {
        if (peek() != wanted) throw new IllegalStateException("Expected " + wanted + " but was " + next + " at line " + line + " column " + column + " path " + getPath());
        next = null;
    }

    private void push(int kind) {
        if (depth + 1 >= stack.length) {
            stack = java.util.Arrays.copyOf(stack, depth * 2);
            counts = java.util.Arrays.copyOf(counts, depth * 2);
        }
        stack[depth] = kind;
        if (depth > 0 || true) counts[depth] = 0;
        depth++;
    }

    private void pop() {
        depth--;
        if (depth == 0) counts[0] = 1;
    }

    public void beginArray() throws IOException { expect(JsonToken.BEGIN_ARRAY); push(LIST); }
    public void endArray() throws IOException { expect(JsonToken.END_ARRAY); pop(); }
    public void beginObject() throws IOException { expect(JsonToken.BEGIN_OBJECT); push(OBJECT); }
    public void endObject() throws IOException { expect(JsonToken.END_OBJECT); pop(); }
    public boolean hasNext() throws IOException { JsonToken one = peek(); return one != JsonToken.END_OBJECT && one != JsonToken.END_ARRAY; }
    public String nextName() throws IOException { expect(JsonToken.NAME); return text; }

    public String nextString() throws IOException {
        JsonToken one = peek();
        if (one != JsonToken.STRING && one != JsonToken.NUMBER) expect(JsonToken.STRING);
        next = null;
        return text;
    }

    public boolean nextBoolean() throws IOException { expect(JsonToken.BOOLEAN); return text.equalsIgnoreCase("true"); }
    public void nextNull() throws IOException { expect(JsonToken.NULL); }

    private String number() throws IOException {
        JsonToken one = peek();
        if (one != JsonToken.STRING && one != JsonToken.NUMBER) expect(JsonToken.NUMBER);
        next = null;
        return text;
    }

    public double nextDouble() throws IOException {
        double out = Double.parseDouble(number());
        if (!lenient && (Double.isNaN(out) || Double.isInfinite(out))) throw bad("JSON forbids NaN and infinities");
        return out;
    }

    public long nextLong() throws IOException {
        String one = number();
        try {
            return Long.parseLong(one);
        } catch (NumberFormatException e) {
            double as = Double.parseDouble(one);
            if ((long) as != as) throw new NumberFormatException("Expected a long but was " + one);
            return (long) as;
        }
    }

    public int nextInt() throws IOException {
        long out = nextLong();
        if ((int) out != out) throw new NumberFormatException("Expected an int but was " + out);
        return (int) out;
    }

    public void skipValue() throws IOException {
        int open = 0;
        do {
            JsonToken one = peek();
            if (one == JsonToken.BEGIN_ARRAY) { beginArray(); open++; }
            else if (one == JsonToken.BEGIN_OBJECT) { beginObject(); open++; }
            else if (one == JsonToken.END_ARRAY) { endArray(); open--; }
            else if (one == JsonToken.END_OBJECT) { endObject(); open--; }
            else if (one == JsonToken.END_DOCUMENT) return;
            else next = null;
        } while (open > 0);
    }

    public void close() throws IOException {
        closed = true;
        next = null;
        in.close();
    }

    public String toString() { return "JsonReader at line " + line + " column " + column; }
}
