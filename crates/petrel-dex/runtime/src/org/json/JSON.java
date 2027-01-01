// SPDX-License-Identifier: GPL-3.0-or-later
package org.json;

final class JSON {
    private JSON() {}

    static JSONException wrong(Object name, Object value, String kind) {
        if (value == null) return new JSONException("No value for " + name);
        return new JSONException("Value " + value + " at " + name + " of type " + value.getClass().getName()
            + " cannot be converted to " + kind);
    }

    static Boolean toBoolean(Object value) {
        if (value instanceof Boolean) return (Boolean) value;
        if (!(value instanceof String)) return null;
        return "true".equalsIgnoreCase((String) value) ? Boolean.TRUE : "false".equalsIgnoreCase((String) value) ? Boolean.FALSE : null;
    }

    static Double toDouble(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        try {
            return value instanceof String ? Double.valueOf((String) value) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer toInteger(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        Double number = toDouble(value);
        return number == null ? null : Integer.valueOf(number.intValue());
    }

    static Long toLong(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return value instanceof String ? Long.valueOf((String) value) : null;
        } catch (NumberFormatException e) {
            Double number = toDouble(value);
            return number == null ? null : Long.valueOf(number.longValue());
        }
    }

    static String toText(Object value) {
        return value instanceof String ? (String) value : value == null ? null : value.toString();
    }

    static double check(double value) throws JSONException {
        if (Double.isInfinite(value) || Double.isNaN(value)) throw new JSONException("Forbidden numeric value: " + value);
        return value;
    }

    static void quote(StringBuilder out, String text) {
        out.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int known = "\t\b\n\r\f".indexOf(c);
            if (c == '"' || c == '\\' || c == '/') out.append('\\').append(c);
            else if (known >= 0) out.append('\\').append("tbnrf".charAt(known));
            else if (c < 32) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        out.append('"');
    }

    private static void line(StringBuilder out, int spaces, int depth) {
        if (spaces <= 0) return;
        out.append('\n');
        for (int i = 0; i < spaces * depth; i++) out.append(' ');
    }

    static void write(StringBuilder out, Object value, int spaces, int depth) throws JSONException {
        if (depth > 200) throw new JSONException("nested too deeply");
        if (value == null || value == JSONObject.NULL) {
            out.append("null");
        } else if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            out.append('{');
            String mark = "";
            for (String key : object.map.keySet()) {
                out.append(mark);
                line(out, spaces, depth + 1);
                quote(out, key);
                out.append(spaces > 0 ? ": " : ":");
                write(out, object.map.get(key), spaces, depth + 1);
                mark = ",";
            }
            if (!mark.isEmpty()) line(out, spaces, depth);
            out.append('}');
        } else if (value instanceof JSONArray) {
            out.append('[');
            String mark = "";
            for (Object item : ((JSONArray) value).items) {
                out.append(mark);
                line(out, spaces, depth + 1);
                write(out, item, spaces, depth + 1);
                mark = ",";
            }
            if (!mark.isEmpty()) line(out, spaces, depth);
            out.append(']');
        } else if (value instanceof Number) {
            out.append(JSONObject.numberToString((Number) value));
        } else if (value instanceof Boolean) {
            out.append(value);
        } else {
            quote(out, value.toString());
        }
    }
}
