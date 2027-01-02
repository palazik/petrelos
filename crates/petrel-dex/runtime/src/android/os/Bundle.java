// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public final class Bundle extends BaseBundle implements Cloneable, Parcelable {
    public static final Bundle EMPTY = new Bundle();
    public static final Parcelable.Creator<Bundle> CREATOR = new Parcelable.Creator<Bundle>() {
        public Bundle createFromParcel(Parcel in) { return in.readBundle(); }
        public Bundle[] newArray(int size) { return new Bundle[size]; }
    };

    public Bundle() {}

    public Bundle(int capacity) {}

    public Bundle(ClassLoader loader) {}

    public Bundle(Bundle other) {
        map.putAll(other.map);
    }

    public Bundle(PersistableBundle other) {
        map.putAll(other.map);
    }

    public void setClassLoader(ClassLoader loader) {}
    public ClassLoader getClassLoader() { return Bundle.class.getClassLoader(); }
    public Object clone() { return new Bundle(this); }
    public Bundle deepCopy() { return new Bundle(this); }
    public boolean hasFileDescriptors() { return false; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeBundle(this); }
    public void putAll(Bundle other) { map.putAll(other.map); }
    public <T extends Parcelable> T getParcelable(String key) { return map.get(key) instanceof Parcelable ? (T) map.get(key) : null; }
    public <T> T getParcelable(String key, Class<T> type) { return type.isInstance(map.get(key)) ? (T) map.get(key) : null; }
    public void putParcelable(String key, Parcelable value) { map.put(key, value); }
    public <T extends Parcelable> ArrayList<T> getParcelableArrayList(String key) { return (ArrayList<T>) getArrayList(key); }
    public void putParcelableArrayList(String key, ArrayList<? extends Parcelable> value) { map.put(key, value); }
    public <T extends Parcelable> android.util.SparseArray<T> getSparseParcelableArray(String key) { return (android.util.SparseArray<T>) map.get(key); }
    public void putSparseParcelableArray(String key, android.util.SparseArray<? extends Parcelable> value) { map.put(key, value); }

    private ArrayList<?> getArrayList(String key) { return map.get(key) instanceof List ? (ArrayList<?>) map.get(key) : null; }

    public CharSequence getCharSequence(String key, CharSequence or) {
        CharSequence value = getCharSequence(key);
        return value == null ? or : value;
    }

    public void putBundle(String key, Bundle value) { map.put(key, value); }
    public Bundle getBundle(String key) { return map.get(key) instanceof Bundle ? (Bundle) map.get(key) : null; }
    public void putCharSequence(String key, CharSequence value) { map.put(key, value); }
    public CharSequence getCharSequence(String key) { return map.get(key) instanceof CharSequence ? (CharSequence) map.get(key) : null; }
    public void putSerializable(String key, Serializable value) { map.put(key, value); }
    public Serializable getSerializable(String key) { return map.get(key) instanceof Serializable ? (Serializable) map.get(key) : null; }
    public void putBinder(String key, IBinder value) { map.put(key, value); }
    public IBinder getBinder(String key) { return map.get(key) instanceof IBinder ? (IBinder) map.get(key) : null; }
    public void putByteArray(String key, byte[] value) { map.put(key, value); }
    public byte[] getByteArray(String key) { return map.get(key) instanceof byte[] ? (byte[]) map.get(key) : null; }
    public void putCharArray(String key, char[] value) { map.put(key, value); }
    public char[] getCharArray(String key) { return map.get(key) instanceof char[] ? (char[]) map.get(key) : null; }
    public void putShortArray(String key, short[] value) { map.put(key, value); }
    public short[] getShortArray(String key) { return map.get(key) instanceof short[] ? (short[]) map.get(key) : null; }
    public void putFloatArray(String key, float[] value) { map.put(key, value); }
    public float[] getFloatArray(String key) { return map.get(key) instanceof float[] ? (float[]) map.get(key) : null; }
    public void putCharSequenceArray(String key, CharSequence[] value) { map.put(key, value); }
    public CharSequence[] getCharSequenceArray(String key) { return map.get(key) instanceof CharSequence[] ? (CharSequence[]) map.get(key) : null; }
    public void putParcelableArray(String key, Parcelable[] value) { map.put(key, value); }
    public Parcelable[] getParcelableArray(String key) { return map.get(key) instanceof Parcelable[] ? (Parcelable[]) map.get(key) : null; }
    public void putSize(String key, android.util.Size value) { map.put(key, value); }
    public android.util.Size getSize(String key) { return map.get(key) instanceof android.util.Size ? (android.util.Size) map.get(key) : null; }
    public void putStringArrayList(String key, ArrayList<String> value) { map.put(key, value); }
    public ArrayList<String> getStringArrayList(String key) { return (ArrayList<String>) getArrayList(key); }
    public void putIntegerArrayList(String key, ArrayList<Integer> value) { map.put(key, value); }
    public ArrayList<Integer> getIntegerArrayList(String key) { return (ArrayList<Integer>) getArrayList(key); }
    public void putCharSequenceArrayList(String key, ArrayList<CharSequence> value) { map.put(key, value); }
    public ArrayList<CharSequence> getCharSequenceArrayList(String key) { return (ArrayList<CharSequence>) getArrayList(key); }

    public void putByte(String key, byte value) { map.put(key, value); }
    public byte getByte(String key) { return getByte(key, (byte) 0); }

    public byte getByte(String key, byte or) {
        Object value = map.get(key);
        return value instanceof Byte ? (Byte) value : or;
    }

    public void putChar(String key, char value) { map.put(key, value); }
    public char getChar(String key) { return getChar(key, (char) 0); }

    public char getChar(String key, char or) {
        Object value = map.get(key);
        return value instanceof Character ? (Character) value : or;
    }

    public void putShort(String key, short value) { map.put(key, value); }
    public short getShort(String key) { return getShort(key, (short) 0); }

    public short getShort(String key, short or) {
        Object value = map.get(key);
        return value instanceof Short ? (Short) value : or;
    }

    public void putFloat(String key, float value) { map.put(key, value); }
    public float getFloat(String key) { return getFloat(key, 0); }

    public float getFloat(String key, float or) {
        Object value = map.get(key);
        return value instanceof Float ? (Float) value : or;
    }
    public void putSizeF(String key, android.util.SizeF value) { map.put(key, value); }
    public android.util.SizeF getSizeF(String key) { return map.get(key) instanceof android.util.SizeF ? (android.util.SizeF) map.get(key) : null; }
    // With a class, a value of another kind is as good as none.
    public <T extends Serializable> T getSerializable(String key, Class<T> type) { return type.isInstance(map.get(key)) ? (T) map.get(key) : null; }

    private static boolean all(Iterable<?> list, Class<?> type) {
        for (Object one : list) if (one != null && !type.isInstance(one)) return false;
        return true;
    }

    public <T> ArrayList<T> getParcelableArrayList(String key, Class<? extends T> type) {
        ArrayList<?> list = getArrayList(key);
        return list != null && all(list, type) ? (ArrayList<T>) list : null;
    }

    public <T> T[] getParcelableArray(String key, Class<T> type) {
        if (!(map.get(key) instanceof Parcelable[])) return null;
        Object[] list = (Object[]) map.get(key);
        if (type.isAssignableFrom(list.getClass().getComponentType())) return (T[]) list;
        if (!all(java.util.Arrays.asList(list), type)) return null;
        T[] out = (T[]) java.lang.reflect.Array.newInstance(type, list.length);
        System.arraycopy(list, 0, out, 0, out.length);
        return out;
    }

    public <T> android.util.SparseArray<T> getSparseParcelableArray(String key, Class<? extends T> type) {
        if (!(map.get(key) instanceof android.util.SparseArray)) return null;
        android.util.SparseArray<?> list = (android.util.SparseArray<?>) map.get(key);
        for (int i = 0; i < list.size(); i++) if (list.valueAt(i) != null && !type.isInstance(list.valueAt(i))) return null;
        return (android.util.SparseArray<T>) list;
    }
}
