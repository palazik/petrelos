// SPDX-License-Identifier: GPL-3.0-or-later
package org.json;

import java.util.ArrayList;
import java.util.Collection;

public class JSONArray {
    final ArrayList<Object> items = new ArrayList<>();

    public JSONArray() {}

    public JSONArray(Collection<?> other) {
        for (Object item : other) items.add(JSONObject.wrap(item));
    }

    public JSONArray(JSONTokener in) throws JSONException {
        Object value = in.nextValue();
        if (!(value instanceof JSONArray)) throw JSON.wrong("the start", value, "JSONArray");
        items.addAll(((JSONArray) value).items);
    }

    public JSONArray(String text) throws JSONException {
        this(new JSONTokener(text));
    }

    public JSONArray(Object array) throws JSONException {
        if (!array.getClass().isArray()) throw new JSONException("Not a primitive array: " + array.getClass());
        int length = java.lang.reflect.Array.getLength(array);
        for (int i = 0; i < length; i++) items.add(JSONObject.wrap(java.lang.reflect.Array.get(array, i)));
    }

    public int length() { return items.size(); }
    public Object opt(int index) { return index < 0 || index >= items.size() ? null : items.get(index); }
    public boolean isNull(int index) { return opt(index) == null || opt(index) == JSONObject.NULL; }
    public Object remove(int index) { return index < 0 || index >= items.size() ? null : items.remove(index); }

    public JSONArray put(Object value) {
        items.add(value);
        return this;
    }

    public JSONArray put(boolean value) { return put((Object) value); }
    public JSONArray put(int value) { return put((Object) value); }
    public JSONArray put(long value) { return put((Object) value); }
    public JSONArray put(double value) throws JSONException { return put((Object) JSON.check(value)); }

    public JSONArray put(int index, Object value) throws JSONException {
        if (value instanceof Number) JSON.check(((Number) value).doubleValue());
        if (index < 0) throw new JSONException("Index " + index + " out of range");
        while (items.size() <= index) items.add(null);
        items.set(index, value);
        return this;
    }

    public JSONArray put(int index, boolean value) throws JSONException { return put(index, (Object) value); }
    public JSONArray put(int index, int value) throws JSONException { return put(index, (Object) value); }
    public JSONArray put(int index, long value) throws JSONException { return put(index, (Object) value); }
    public JSONArray put(int index, double value) throws JSONException { return put(index, (Object) value); }

    private <T> T some(int index, T value, String kind) throws JSONException {
        if (index < 0 || index >= items.size()) throw new JSONException("Index " + index + " out of range [0.." + items.size() + ")");
        if (value == null) throw JSON.wrong(index, opt(index), kind);
        return value;
    }

    private static <T> T or(T value, T other) { return value == null ? other : value; }

    public Object get(int index) throws JSONException { return some(index, opt(index), "Object"); }
    public boolean getBoolean(int index) throws JSONException { return some(index, JSON.toBoolean(opt(index)), "boolean"); }
    public double getDouble(int index) throws JSONException { return some(index, JSON.toDouble(opt(index)), "double"); }
    public int getInt(int index) throws JSONException { return some(index, JSON.toInteger(opt(index)), "int"); }
    public long getLong(int index) throws JSONException { return some(index, JSON.toLong(opt(index)), "long"); }
    public String getString(int index) throws JSONException { return some(index, JSON.toText(opt(index)), "String"); }
    public JSONArray getJSONArray(int index) throws JSONException { return some(index, optJSONArray(index), "JSONArray"); }
    public JSONObject getJSONObject(int index) throws JSONException { return some(index, optJSONObject(index), "JSONObject"); }
    public boolean optBoolean(int index) { return optBoolean(index, false); }
    public boolean optBoolean(int index, boolean or) { return or(JSON.toBoolean(opt(index)), or); }
    public double optDouble(int index) { return optDouble(index, Double.NaN); }
    public double optDouble(int index, double or) { return or(JSON.toDouble(opt(index)), or); }
    public int optInt(int index) { return optInt(index, 0); }
    public int optInt(int index, int or) { return or(JSON.toInteger(opt(index)), or); }
    public long optLong(int index) { return optLong(index, 0); }
    public long optLong(int index, long or) { return or(JSON.toLong(opt(index)), or); }
    public String optString(int index) { return optString(index, ""); }
    public String optString(int index, String or) { return or(JSON.toText(opt(index)), or); }
    public JSONArray optJSONArray(int index) { return opt(index) instanceof JSONArray ? (JSONArray) opt(index) : null; }
    public JSONObject optJSONObject(int index) { return opt(index) instanceof JSONObject ? (JSONObject) opt(index) : null; }

    public String join(String mark) throws JSONException {
        StringBuilder out = new StringBuilder();
        for (Object item : items) {
            if (out.length() > 0) out.append(mark);
            JSON.write(out, item, 0, 0);
        }
        return out.toString();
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

    public boolean equals(Object other) { return other instanceof JSONArray && ((JSONArray) other).items.equals(items); }
    public int hashCode() { return items.hashCode(); }
}
