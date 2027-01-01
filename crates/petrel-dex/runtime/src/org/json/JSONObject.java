// SPDX-License-Identifier: GPL-3.0-or-later
package org.json;

import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public class JSONObject {
    public static final Object NULL = new Object() {
        public boolean equals(Object other) { return other == this || other == null; }
        public int hashCode() { return 0; }
        public String toString() { return "null"; }
    };

    final LinkedHashMap<String, Object> map = new LinkedHashMap<>();

    public JSONObject() {}

    public JSONObject(Map<?, ?> other) {
        for (Map.Entry<?, ?> entry : other.entrySet()) {
            if (entry.getKey() == null) throw new NullPointerException("key == null");
            map.put((String) entry.getKey(), wrap(entry.getValue()));
        }
    }

    public JSONObject(JSONTokener in) throws JSONException {
        Object value = in.nextValue();
        if (!(value instanceof JSONObject)) throw JSON.wrong("the start", value, "JSONObject");
        map.putAll(((JSONObject) value).map);
    }

    public JSONObject(String text) throws JSONException {
        this(new JSONTokener(text));
    }

    public JSONObject(JSONObject other, String[] names) {
        for (String name : names) if (other.has(name)) map.put(name, other.opt(name));
    }

    public static Object wrap(Object value) {
        if (value == null) return NULL;
        if (value instanceof JSONArray || value instanceof JSONObject || value.equals(NULL)) return value;
        if (value instanceof Collection) return new JSONArray((Collection<?>) value);
        if (value instanceof Map) return new JSONObject((Map<?, ?>) value);
        try {
            if (value.getClass().isArray()) return new JSONArray(value);
        } catch (JSONException e) {
            return null;
        }
        if (value instanceof Boolean || value instanceof Number || value instanceof String) return value;
        return value.toString();
    }

    public static String quote(String text) {
        StringBuilder out = new StringBuilder();
        JSON.quote(out, text == null ? "" : text);
        return out.toString();
    }

    public static String numberToString(Number number) throws JSONException {
        double value = JSON.check(number.doubleValue());
        if (value == 0 && 1 / value < 0) return "-0";
        long whole = number.longValue();
        return value == whole ? Long.toString(whole) : number.toString();
    }

    public int length() { return map.size(); }
    public boolean has(String name) { return map.containsKey(name); }
    public boolean isNull(String name) { return opt(name) == null || opt(name) == NULL; }
    public Object opt(String name) { return map.get(name); }
    public Object remove(String name) { return map.remove(name); }
    public Iterator<String> keys() { return map.keySet().iterator(); }
    public java.util.Set<String> keySet() { return map.keySet(); }
    public JSONArray names() { return map.isEmpty() ? null : new JSONArray(map.keySet()); }

    public JSONObject put(String name, Object value) throws JSONException {
        if (value == null) {
            map.remove(name);
            return this;
        }
        if (value instanceof Number) JSON.check(((Number) value).doubleValue());
        if (name == null) throw new JSONException("Names must be non-null");
        map.put(name, value);
        return this;
    }

    public JSONObject put(String name, boolean value) throws JSONException { return put(name, (Object) value); }
    public JSONObject put(String name, double value) throws JSONException { return put(name, (Object) value); }
    public JSONObject put(String name, int value) throws JSONException { return put(name, (Object) value); }
    public JSONObject put(String name, long value) throws JSONException { return put(name, (Object) value); }
    public JSONObject putOpt(String name, Object value) throws JSONException { return name == null || value == null ? this : put(name, value); }

    public JSONObject accumulate(String name, Object value) throws JSONException {
        Object now = opt(name);
        if (now == null) return put(name, value);
        if (!(now instanceof JSONArray)) map.put(name, now = new JSONArray().put(now));
        ((JSONArray) now).put(value);
        return this;
    }

    private <T> T some(String name, T value, String kind) throws JSONException {
        if (value == null) throw JSON.wrong(name, opt(name), kind);
        return value;
    }

    private static <T> T or(T value, T other) { return value == null ? other : value; }

    public Object get(String name) throws JSONException { return some(name, opt(name), "Object"); }
    public boolean getBoolean(String name) throws JSONException { return some(name, JSON.toBoolean(opt(name)), "boolean"); }
    public double getDouble(String name) throws JSONException { return some(name, JSON.toDouble(opt(name)), "double"); }
    public int getInt(String name) throws JSONException { return some(name, JSON.toInteger(opt(name)), "int"); }
    public long getLong(String name) throws JSONException { return some(name, JSON.toLong(opt(name)), "long"); }
    public String getString(String name) throws JSONException { return some(name, JSON.toText(opt(name)), "String"); }
    public JSONArray getJSONArray(String name) throws JSONException { return some(name, optJSONArray(name), "JSONArray"); }
    public JSONObject getJSONObject(String name) throws JSONException { return some(name, optJSONObject(name), "JSONObject"); }
    public boolean optBoolean(String name) { return optBoolean(name, false); }
    public boolean optBoolean(String name, boolean or) { return or(JSON.toBoolean(opt(name)), or); }
    public double optDouble(String name) { return optDouble(name, Double.NaN); }
    public double optDouble(String name, double or) { return or(JSON.toDouble(opt(name)), or); }
    public int optInt(String name) { return optInt(name, 0); }
    public int optInt(String name, int or) { return or(JSON.toInteger(opt(name)), or); }
    public long optLong(String name) { return optLong(name, 0); }
    public long optLong(String name, long or) { return or(JSON.toLong(opt(name)), or); }
    public String optString(String name) { return optString(name, ""); }
    public String optString(String name, String or) { return or(JSON.toText(opt(name)), or); }
    public JSONArray optJSONArray(String name) { return opt(name) instanceof JSONArray ? (JSONArray) opt(name) : null; }
    public JSONObject optJSONObject(String name) { return opt(name) instanceof JSONObject ? (JSONObject) opt(name) : null; }

    public JSONArray toJSONArray(JSONArray names) {
        if (names == null || names.length() == 0) return null;
        JSONArray out = new JSONArray();
        for (int i = 0; i < names.length(); i++) out.put(opt(names.optString(i)));
        return out;
    }

    public String toString(int spaces) throws JSONException {
        StringBuilder out = new StringBuilder();
        JSON.write(out, this, spaces, 0);
        return out.toString();
    }

    public String toString() {
        try {
            return toString(0);
        } catch (JSONException e) {
            return null;
        }
    }
}
