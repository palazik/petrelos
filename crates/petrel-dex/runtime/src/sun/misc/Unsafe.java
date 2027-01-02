// SPDX-License-Identifier: GPL-3.0-or-later
package sun.misc;

import java.lang.reflect.Field;
import java.util.ArrayList;
import petrel.Members;

/**
 * Libraries reach for this when they share something between threads. An "offset" is the number of a field that was
 * asked for, or a place in an array: nothing here can get at memory. Threads never run at the same moment, so a lock
 * is enough. The numbers are small, because there are libraries that keep only 20 bits of them.
 */
public final class Unsafe {
    private static final Unsafe theUnsafe = new Unsafe();
    private static final ArrayList<Field> FIELDS = new ArrayList<>();
    private static final ArrayList<int[]> NUMBERS = new ArrayList<>();
    private static final int FIRST = 16;
    public static final int INVALID_FIELD_OFFSET = -1;

    private Unsafe() {}
    public static Unsafe getUnsafe() { return theUnsafe; }

    public long objectFieldOffset(Field field) {
        synchronized (FIELDS) {
            int at = FIELDS.indexOf(field);
            if (at < 0) {
                at = FIELDS.size();
                field.setAccessible(true);
                FIELDS.add(field);
                NUMBERS.add(new int[] {field.petrelNumber()});
            }
            return FIRST + at * 8L;
        }
    }

    /** Which field it is, or -1 for a place in an array. */
    private static int field(Object of, long offset) { return of.getClass().isArray() ? -1 : (int) (offset - FIRST) / 8; }

    public long staticFieldOffset(Field field) { return objectFieldOffset(field); }
    public Object staticFieldBase(Field field) { return field.getDeclaringClass(); }
    public int arrayBaseOffset(Class<?> type) { return 16; }

    public int arrayIndexScale(Class<?> type) {
        Class<?> part = type.getComponentType();
        return part == byte.class || part == boolean.class ? 1 : part == char.class || part == short.class ? 2 : part == long.class || part == double.class ? 8 : 4;
    }

    private static int index(Object array, long offset) { return (int) ((offset - 16) / theUnsafe.arrayIndexScale(array.getClass())); }

    private static long raw(Object from, long offset) {
        int at = field(from, offset);
        if (at >= 0) return Members.getRaw(FIELDS.get(at).getDeclaringClass(), NUMBERS.get(at)[0], from);
        int i = index(from, offset);
        if (from instanceof int[]) return ((int[]) from)[i];
        if (from instanceof long[]) return ((long[]) from)[i];
        if (from instanceof byte[]) return ((byte[]) from)[i];
        if (from instanceof boolean[]) return ((boolean[]) from)[i] ? 1 : 0;
        if (from instanceof char[]) return ((char[]) from)[i];
        if (from instanceof short[]) return ((short[]) from)[i];
        if (from instanceof float[]) return Float.floatToRawIntBits(((float[]) from)[i]);
        return Double.doubleToRawLongBits(((double[]) from)[i]);
    }

    private static void raw(Object to, long offset, long value) {
        int at = field(to, offset);
        if (at >= 0) {
            Members.setRaw(FIELDS.get(at).getDeclaringClass(), NUMBERS.get(at)[0], to, value);
            return;
        }
        int i = index(to, offset);
        if (to instanceof int[]) ((int[]) to)[i] = (int) value;
        else if (to instanceof long[]) ((long[]) to)[i] = value;
        else if (to instanceof byte[]) ((byte[]) to)[i] = (byte) value;
        else if (to instanceof boolean[]) ((boolean[]) to)[i] = value != 0;
        else if (to instanceof char[]) ((char[]) to)[i] = (char) value;
        else if (to instanceof short[]) ((short[]) to)[i] = (short) value;
        else if (to instanceof float[]) ((float[]) to)[i] = Float.intBitsToFloat((int) value);
        else ((double[]) to)[i] = Double.longBitsToDouble(value);
    }

    public Object getObject(Object from, long offset) {
        int at = field(from, offset);
        if (at < 0) return ((Object[]) from)[index(from, offset)];
        return Members.getObject(FIELDS.get(at).getDeclaringClass(), NUMBERS.get(at)[0], from);
    }

    public void putObject(Object to, long offset, Object value) {
        int at = field(to, offset);
        if (at < 0) {
            ((Object[]) to)[index(to, offset)] = value;
            return;
        }
        Members.setObject(FIELDS.get(at).getDeclaringClass(), NUMBERS.get(at)[0], to, value);
    }

    public synchronized boolean compareAndSwapInt(Object on, long offset, int old, int value) {
        if ((int) raw(on, offset) != old) return false;
        raw(on, offset, value);
        return true;
    }

    public synchronized boolean compareAndSwapLong(Object on, long offset, long old, long value) {
        if (raw(on, offset) != old) return false;
        raw(on, offset, value);
        return true;
    }

    public synchronized boolean compareAndSwapObject(Object on, long offset, Object old, Object value) {
        if (getObject(on, offset) != old) return false;
        putObject(on, offset, value);
        return true;
    }

    public int getInt(Object from, long offset) { return (int) raw(from, offset); }
    public int getIntVolatile(Object from, long offset) { return (int) raw(from, offset); }
    public long getLong(Object from, long offset) { return raw(from, offset); }
    public long getLongVolatile(Object from, long offset) { return raw(from, offset); }
    public Object getObjectVolatile(Object from, long offset) { return getObject(from, offset); }
    public boolean getBoolean(Object from, long offset) { return raw(from, offset) != 0; }
    public byte getByte(Object from, long offset) { return (byte) raw(from, offset); }
    public char getChar(Object from, long offset) { return (char) raw(from, offset); }
    public short getShort(Object from, long offset) { return (short) raw(from, offset); }
    public float getFloat(Object from, long offset) { return Float.intBitsToFloat((int) raw(from, offset)); }
    public double getDouble(Object from, long offset) { return Double.longBitsToDouble(raw(from, offset)); }
    public void putInt(Object to, long offset, int value) { raw(to, offset, value); }
    public void putIntVolatile(Object to, long offset, int value) { raw(to, offset, value); }
    public void putOrderedInt(Object to, long offset, int value) { raw(to, offset, value); }
    public void putLong(Object to, long offset, long value) { raw(to, offset, value); }
    public void putLongVolatile(Object to, long offset, long value) { raw(to, offset, value); }
    public void putOrderedLong(Object to, long offset, long value) { raw(to, offset, value); }
    public void putObjectVolatile(Object to, long offset, Object value) { putObject(to, offset, value); }
    public void putOrderedObject(Object to, long offset, Object value) { putObject(to, offset, value); }
    public void putBoolean(Object to, long offset, boolean value) { raw(to, offset, value ? 1 : 0); }
    public void putByte(Object to, long offset, byte value) { raw(to, offset, value); }
    public void putChar(Object to, long offset, char value) { raw(to, offset, value); }
    public void putShort(Object to, long offset, short value) { raw(to, offset, value); }
    public void putFloat(Object to, long offset, float value) { raw(to, offset, Float.floatToRawIntBits(value)); }
    public void putDouble(Object to, long offset, double value) { raw(to, offset, Double.doubleToRawLongBits(value)); }
    public synchronized int getAndAddInt(Object on, long offset, int more) { int old = getInt(on, offset); putInt(on, offset, old + more); return old; }
    public synchronized long getAndAddLong(Object on, long offset, long more) { long old = getLong(on, offset); putLong(on, offset, old + more); return old; }
    public synchronized int getAndSetInt(Object on, long offset, int value) { int old = getInt(on, offset); putInt(on, offset, value); return old; }
    public synchronized long getAndSetLong(Object on, long offset, long value) { long old = getLong(on, offset); putLong(on, offset, value); return old; }
    public synchronized Object getAndSetObject(Object on, long offset, Object value) { Object old = getObject(on, offset); putObject(on, offset, value); return old; }
    public Object allocateInstance(Class<?> type) throws InstantiationException { return Members.allocate(type); }
    public void park(boolean absolute, long time) { if (absolute) java.util.concurrent.locks.LockSupport.parkUntil(time); else if (time == 0) java.util.concurrent.locks.LockSupport.park(); else java.util.concurrent.locks.LockSupport.parkNanos(time); }
    public void unpark(Object thread) { java.util.concurrent.locks.LockSupport.unpark((Thread) thread); }
    public void loadFence() {}
    public void storeFence() {}
    public void fullFence() {}
}
