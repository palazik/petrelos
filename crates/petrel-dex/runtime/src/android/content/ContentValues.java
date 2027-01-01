// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** One row: values by the names of their columns. */
public final class ContentValues implements Parcelable {
    public static final String TAG = "ContentValues";
    public static final Parcelable.Creator<ContentValues> CREATOR = new Parcelable.Creator<ContentValues>() {
        public ContentValues createFromParcel(Parcel in) { return (ContentValues) in.readValue(null); }
        public ContentValues[] newArray(int size) { return new ContentValues[size]; }
    };

    private final HashMap<String, Object> map;

    public ContentValues() {
        map = new HashMap<>();
    }

    public ContentValues(int size) {
        map = new HashMap<>();
    }

    public ContentValues(ContentValues other) {
        map = new HashMap<>(other.map);
    }

    public void put(String key, String value) { map.put(key, value); }
    public void putAll(ContentValues other) { map.putAll(other.map); }
    public void put(String key, Byte value) { map.put(key, value); }
    public void put(String key, Short value) { map.put(key, value); }
    public void put(String key, Integer value) { map.put(key, value); }
    public void put(String key, Long value) { map.put(key, value); }
    public void put(String key, Float value) { map.put(key, value); }
    public void put(String key, Double value) { map.put(key, value); }
    public void put(String key, Boolean value) { map.put(key, value); }
    public void put(String key, byte[] value) { map.put(key, value); }
    public void putNull(String key) { map.put(key, null); }
    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public void remove(String key) { map.remove(key); }
    public void clear() { map.clear(); }
    public boolean containsKey(String key) { return map.containsKey(key); }
    public Object get(String key) { return map.get(key); }
    public Set<Map.Entry<String, Object>> valueSet() { return map.entrySet(); }
    public Set<String> keySet() { return map.keySet(); }
    public byte[] getAsByteArray(String key) { return map.get(key) instanceof byte[] ? (byte[]) map.get(key) : null; }
    public String getAsString(String key) { return map.get(key) == null ? null : map.get(key).toString(); }

    private Number number(String key) {
        Object value = map.get(key);
        if (value instanceof Number) return (Number) value;
        if (!(value instanceof CharSequence)) return null;
        try {
            return new java.math.BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public Long getAsLong(String key) { return number(key) == null ? null : (Long) number(key).longValue(); }
    public Integer getAsInteger(String key) { return number(key) == null ? null : (Integer) number(key).intValue(); }
    public Short getAsShort(String key) { return number(key) == null ? null : (Short) number(key).shortValue(); }
    public Byte getAsByte(String key) { return number(key) == null ? null : (Byte) number(key).byteValue(); }
    public Double getAsDouble(String key) { return number(key) == null ? null : (Double) number(key).doubleValue(); }
    public Float getAsFloat(String key) { return number(key) == null ? null : (Float) number(key).floatValue(); }

    public Boolean getAsBoolean(String key) {
        Object value = map.get(key);
        if (value instanceof Boolean) return (Boolean) value;
        if (value instanceof CharSequence) return value.toString().equalsIgnoreCase("true") || value.toString().equals("1");
        return value instanceof Number ? (Boolean) (((Number) value).intValue() != 0) : null;
    }

    public void putStringArrayList(String key, ArrayList<String> value) { map.put(key, value); }
    public ArrayList<String> getStringArrayList(String key) { return (ArrayList<String>) map.get(key); }
    public boolean equals(Object other) { return other instanceof ContentValues && ((ContentValues) other).map.equals(map); }
    public int hashCode() { return map.hashCode(); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

    public String toString() {
        StringBuilder out = new StringBuilder();
        for (String key : map.keySet()) out.append(out.length() > 0 ? " " : "").append(key).append("=").append(getAsString(key));
        return out.toString();
    }
}
