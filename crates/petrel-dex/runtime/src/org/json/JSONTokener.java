// SPDX-License-Identifier: GPL-3.0-or-later
package org.json;

public class JSONTokener {
    private final String text;
    private int at, depth;

    public JSONTokener(String text) {
        this.text = text != null && text.startsWith("\ufeff") ? text.substring(1) : text;
    }

    public JSONException syntaxError(String message) { return new JSONException(message + this); }
    public String toString() { return " at character " + at + " of " + text; }
    public boolean more() { return at < text.length(); }
    public char next() { return at < text.length() ? text.charAt(at++) : 0; }
    public void back() { if (at > 0) at--; }

    /** The next sign that is no space and in no comment, or 0. */
    public char nextClean() throws JSONException {
        while (at < text.length()) {
            char c = text.charAt(at++);
            if (c == '#' || c == '/' && text.startsWith("/", at)) {
                while (at < text.length() && text.charAt(at) != '\n') at++;
            } else if (c == '/' && text.startsWith("*", at)) {
                int end = text.indexOf("*/", at);
                if (end < 0) throw syntaxError("Unterminated comment");
                at = end + 2;
            } else if (" \t\n\r".indexOf(c) < 0) {
                return c;
            }
        }
        return 0;
    }

    public Object nextValue() throws JSONException {
        char c = nextClean();
        if (c == 0) throw syntaxError("End of input");
        if (c == '\'' || c == '"') return nextString(c);
        if (c != '{' && c != '[') {
            at--;
            return literal();
        }
        if (++depth > 200) throw syntaxError("Nesting too deep");
        Object out = c == '{' ? object() : array();
        depth--;
        return out;
    }

    private JSONObject object() throws JSONException {
        JSONObject out = new JSONObject();
        char c = nextClean();
        if (c == '}') return out;
        at--;
        for (;;) {
            Object name = nextValue();
            if (!(name instanceof String)) throw syntaxError("Names must be strings, but " + name + " is not");
            c = nextClean();
            if (c != ':' && c != '=') throw syntaxError("Expected ':' after " + name);
            if (text.startsWith(">", at)) at++;
            out.map.put((String) name, nextValue());
            c = nextClean();
            if (c == '}') return out;
            if (c != ',' && c != ';') throw syntaxError("Unterminated object");
        }
    }

    private JSONArray array() throws JSONException {
        JSONArray out = new JSONArray();
        boolean mark = false;
        for (;;) {
            char c = nextClean();
            if (c == 0) throw syntaxError("Unterminated array");
            if (c == ']') {
                if (mark) out.put((Object) null);
                return out;
            }
            if (c == ',' || c == ';') {
                out.put((Object) null);
                mark = true;
                continue;
            }
            at--;
            out.put(nextValue());
            c = nextClean();
            if (c == ']') return out;
            if (c != ',' && c != ';') throw syntaxError("Unterminated array");
            mark = true;
        }
    }

    public String nextString(char quote) throws JSONException {
        StringBuilder out = new StringBuilder();
        while (at < text.length()) {
            char c = text.charAt(at++);
            if (c == quote) return out.toString();
            if (c == '\\') {
                if (at >= text.length()) throw syntaxError("Unterminated escape sequence");
                c = text.charAt(at++);
                int known = "tbnrf".indexOf(c);
                if (known >= 0) {
                    c = "\t\b\n\r\f".charAt(known);
                } else if (c == 'u') {
                    try {
                        c = (char) Integer.parseInt(text.substring(at, at + 4), 16);
                        at += 4;
                    } catch (RuntimeException e) {
                        throw syntaxError("Invalid escape sequence");
                    }
                }
            }
            out.append(c);
        }
        throw syntaxError("Unterminated string");
    }

    private Object literal() throws JSONException {
        int start = at;
        while (at < text.length() && "{}[]/\\:,=;# \t\f\r\n".indexOf(text.charAt(at)) < 0) at++;
        String word = text.substring(start, at);
        if (word.isEmpty()) throw syntaxError("Expected literal value");
        if ("null".equalsIgnoreCase(word)) return JSONObject.NULL;
        if ("true".equalsIgnoreCase(word)) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(word)) return Boolean.FALSE;
        try {
            if (word.indexOf('.') < 0) {
                long value = word.startsWith("0x") || word.startsWith("0X") ? Long.parseLong(word.substring(2), 16) : Long.parseLong(word);
                return value == (int) value ? (Object) (int) value : (Object) value;
            }
        } catch (NumberFormatException e) {
            // It may be a number with a point or a power.
        }
        try {
            return Double.valueOf(word);
        } catch (NumberFormatException e) {
            return word;
        }
    }
}
