// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A row of things that are read again in the order in which they were written. They stay objects. */
public final class Parcel {
    public static final Parcelable.Creator<String> STRING_CREATOR = new Parcelable.Creator<String>() {
        public String createFromParcel(Parcel in) { return in.readString(); }
        public String[] newArray(int size) { return new String[size]; }
    };

    private final ArrayList<Object> items = new ArrayList<>();
    private int at;

    private Parcel() {}

    public static Parcel obtain() { return new Parcel(); }
    public void recycle() { items.clear(); at = 0; }
    public int dataPosition() { return at * 4; }
    public int dataSize() { return items.size() * 4; }
    public int dataAvail() { return (items.size() - at) * 4; }
    public int dataCapacity() { return dataSize(); }
    public void setDataPosition(int place) { at = place / 4; }
    public void setDataCapacity(int size) {}
    public boolean hasFileDescriptors() { return false; }
    public byte[] marshall() { throw new UnsupportedOperationException("Parcel.marshall is not supported"); }
    public void unmarshall(byte[] bytes, int start, int count) { throw new UnsupportedOperationException("Parcel.unmarshall is not supported"); }

    public void setDataSize(int size) {
        while (items.size() > size / 4) items.remove(items.size() - 1);
        while (items.size() < size / 4) items.add(null);
    }

    public void appendFrom(Parcel other, int start, int length) {
        for (int i = start / 4; i < (start + length) / 4; i++) put(other.items.get(i));
    }

    private void put(Object value) {
        if (at < items.size()) items.set(at, value);
        else items.add(value);
        at++;
    }

    private Object take() { return at < items.size() ? items.get(at++) : null; }

    private Number number() {
        Object value = take();
        return value instanceof Number ? (Number) value : 0;
    }

    public void writeInt(int value) { put(value); }
    public void writeLong(long value) { put(value); }
    public void writeFloat(float value) { put(value); }
    public void writeDouble(double value) { put(value); }
    public void writeByte(byte value) { put((int) value); }
    public void writeBoolean(boolean value) { put(value ? 1 : 0); }
    public void writeString(String value) { put(value); }
    public void writeCharSequence(CharSequence value) { put(value); }
    public void writeStrongBinder(IBinder value) { put(value); }
    public void writeStrongInterface(IInterface value) { put(value == null ? null : value.asBinder()); }
    public void writeSerializable(java.io.Serializable value) { put(value); }
    public void writeBundle(Bundle value) { put(value == null ? null : new Bundle(value)); }
    public void writePersistableBundle(PersistableBundle value) { put(value); }
    public void writeValue(Object value) { put(value); }
    public void writeParcelable(Parcelable value, int flags) { put(value); }
    public void writeByteArray(byte[] value) { put(value == null ? null : value.clone()); }
    public void writeByteArray(byte[] value, int start, int count) { put(java.util.Arrays.copyOfRange(value, start, start + count)); }
    public void writeIntArray(int[] value) { put(value == null ? null : value.clone()); }
    public void writeLongArray(long[] value) { put(value == null ? null : value.clone()); }
    public void writeFloatArray(float[] value) { put(value == null ? null : value.clone()); }
    public void writeDoubleArray(double[] value) { put(value == null ? null : value.clone()); }
    public void writeBooleanArray(boolean[] value) { put(value == null ? null : value.clone()); }
    public void writeCharArray(char[] value) { put(value == null ? null : value.clone()); }
    public void writeStringArray(String[] value) { put(value == null ? null : value.clone()); }
    public void writeArray(Object[] value) { put(value == null ? null : value.clone()); }
    public void writeList(List value) { put(value == null ? null : new ArrayList<>(value)); }
    public void writeStringList(List<String> value) { writeList(value); }
    public void writeMap(Map value) { put(value == null ? null : new java.util.HashMap<>(value)); }
    public <T extends Parcelable> void writeTypedList(List<T> value) { writeList(value); }
    public <T extends Parcelable> void writeTypedArray(T[] value, int flags) { writeArray(value); }
    public <T extends Parcelable> void writeParcelableArray(T[] value, int flags) { writeArray(value); }
    public void writeParcelableList(List value, int flags) { writeList(value); }
    public void writeTypedObject(Parcelable value, int flags) { put(value); }
    public void writeSparseArray(android.util.SparseArray value) { put(value == null ? null : value.clone()); }
    public void writeSparseBooleanArray(android.util.SparseBooleanArray value) { put(value == null ? null : value.clone()); }
    public void writeException(Exception error) { put(error); }
    public void writeNoException() { put(null); }
    public void writeInterfaceToken(String name) { put(name); }
    public void enforceInterface(String name) { take(); }

    public int readInt() { return number().intValue(); }
    public long readLong() { return number().longValue(); }
    public float readFloat() { return number().floatValue(); }
    public double readDouble() { return number().doubleValue(); }
    public byte readByte() { return number().byteValue(); }
    public boolean readBoolean() { return readInt() != 0; }
    public String readString() { return (String) take(); }
    public CharSequence readCharSequence() { return (CharSequence) take(); }
    public IBinder readStrongBinder() { return (IBinder) take(); }
    public java.io.Serializable readSerializable() { return (java.io.Serializable) take(); }
    public Bundle readBundle() { return (Bundle) take(); }
    public Bundle readBundle(ClassLoader loader) { return readBundle(); }
    public PersistableBundle readPersistableBundle() { return (PersistableBundle) take(); }
    public Object readValue(ClassLoader loader) { return take(); }
    public <T extends Parcelable> T readParcelable(ClassLoader loader) { return (T) take(); }
    public byte[] createByteArray() { return (byte[]) take(); }
    public int[] createIntArray() { return (int[]) take(); }
    public long[] createLongArray() { return (long[]) take(); }
    public float[] createFloatArray() { return (float[]) take(); }
    public double[] createDoubleArray() { return (double[]) take(); }
    public boolean[] createBooleanArray() { return (boolean[]) take(); }
    public char[] createCharArray() { return (char[]) take(); }
    public String[] createStringArray() { return (String[]) take(); }
    public Object[] readArray(ClassLoader loader) { return (Object[]) take(); }
    public Parcelable[] readParcelableArray(ClassLoader loader) { return (Parcelable[]) take(); }
    public <T> T readTypedObject(Parcelable.Creator<T> creator) { return (T) take(); }
    public android.util.SparseArray readSparseArray(ClassLoader loader) { return (android.util.SparseArray) take(); }
    public android.util.SparseBooleanArray readSparseBooleanArray() { return (android.util.SparseBooleanArray) take(); }

    private static ArrayList copy(Object list) { return list == null ? null : new ArrayList((List) list); }
    public ArrayList readArrayList(ClassLoader loader) { return copy(take()); }
    public java.util.HashMap readHashMap(ClassLoader loader) { return (java.util.HashMap) take(); }
    public void readMap(Map out, ClassLoader loader) { out.putAll((Map) take()); }
    public ArrayList<String> createStringArrayList() { return copy(take()); }
    public <T> ArrayList<T> createTypedArrayList(Parcelable.Creator<T> creator) { return copy(take()); }
    public void readByteArray(byte[] out) { byte[] in = createByteArray(); System.arraycopy(in, 0, out, 0, out.length); }
    public void readIntArray(int[] out) { int[] in = createIntArray(); System.arraycopy(in, 0, out, 0, out.length); }
    public void readLongArray(long[] out) { long[] in = createLongArray(); System.arraycopy(in, 0, out, 0, out.length); }
    public void readFloatArray(float[] out) { float[] in = createFloatArray(); System.arraycopy(in, 0, out, 0, out.length); }
    public void readBooleanArray(boolean[] out) { boolean[] in = createBooleanArray(); System.arraycopy(in, 0, out, 0, out.length); }
    public void readStringArray(String[] out) { String[] in = createStringArray(); System.arraycopy(in, 0, out, 0, out.length); }
    public <T> void readTypedArray(T[] out, Parcelable.Creator<T> creator) { Object[] in = (Object[]) take(); System.arraycopy(in, 0, out, 0, out.length); }

    public <T> T[] createTypedArray(Parcelable.Creator<T> creator) {
        Object[] in = (Object[]) take();
        if (in == null) return null;
        T[] out = creator.newArray(in.length);
        System.arraycopy(in, 0, out, 0, in.length);
        return out;
    }

    private void fill(List out) {
        List in = (List) take();
        out.clear();
        if (in != null) out.addAll(in);
    }

    public void readList(List out, ClassLoader loader) { fill(out); }
    public void readStringList(List<String> out) { fill(out); }
    public <T> void readTypedList(List<T> out, Parcelable.Creator<T> creator) { fill(out); }

    public void readException() {
        Object error = take();
        if (error instanceof RuntimeException) throw (RuntimeException) error;
    }
}
