// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/** Reads what an ObjectOutputStream has written. */
public class ObjectInputStream extends InputStream implements ObjectInput, ObjectStreamConstants {
    public abstract static class GetField {
        public abstract ObjectStreamClass getObjectStreamClass();
        public abstract boolean defaulted(String name) throws IOException;
        public abstract boolean get(String name, boolean or) throws IOException;
        public abstract byte get(String name, byte or) throws IOException;
        public abstract char get(String name, char or) throws IOException;
        public abstract short get(String name, short or) throws IOException;
        public abstract int get(String name, int or) throws IOException;
        public abstract long get(String name, long or) throws IOException;
        public abstract float get(String name, float or) throws IOException;
        public abstract double get(String name, double or) throws IOException;
        public abstract Object get(String name, Object or) throws IOException;
    }

    private static final class Values extends GetField {
        final ObjectStreamClass type;
        final HashMap<String, Object> map = new HashMap<>();
        Values(ObjectStreamClass type) { this.type = type; }
        private Object of(String name, Object or) { return map.containsKey(name) ? map.get(name) : or; }
        public ObjectStreamClass getObjectStreamClass() { return type; }
        public boolean defaulted(String name) { return !map.containsKey(name); }
        public boolean get(String name, boolean or) { return (Boolean) of(name, or); }
        public byte get(String name, byte or) { return (Byte) of(name, or); }
        public char get(String name, char or) { return (Character) of(name, or); }
        public short get(String name, short or) { return (Short) of(name, or); }
        public int get(String name, int or) { return (Integer) of(name, or); }
        public long get(String name, long or) { return (Long) of(name, or); }
        public float get(String name, float or) { return (Float) of(name, or); }
        public double get(String name, double or) { return (Double) of(name, or); }
        public Object get(String name, Object or) { return of(name, or); }
    }

    /** What is in the blocks. */
    private final class Blocks extends InputStream {
        private boolean more() throws IOException {
            while (left == 0) {
                int tag = peek();
                if (tag == TC_BLOCKDATA) {
                    tag();
                    left = in.readUnsignedByte();
                } else if (tag == TC_BLOCKDATALONG) {
                    tag();
                    left = in.readInt();
                } else return false;
            }
            return true;
        }

        public int read() throws IOException {
            if (!more()) return -1;
            left--;
            return in.readUnsignedByte();
        }

        public int read(byte[] out, int from, int count) throws IOException {
            if (count == 0) return 0;
            if (!more()) return -1;
            int got = in.read(out, from, Math.min(count, left));
            if (got > 0) left -= got;
            return got;
        }

        public int available() throws IOException { return left; }
    }

    private final DataInputStream in;
    private final DataInputStream data = new DataInputStream(new Blocks());
    private final ArrayList<Object> seen = new ArrayList<>();
    private final ArrayList<ObjectInputValidation> checks = new ArrayList<>();
    private int ahead = -2, left, depth;
    private Object now;
    private ObjectStreamClass kind;
    private boolean swaps;

    public ObjectInputStream(InputStream from) throws IOException {
        in = new DataInputStream(from);
        readStreamHeader();
    }

    protected ObjectInputStream() throws IOException { in = null; }

    protected void readStreamHeader() throws IOException {
        int magic = in.readUnsignedShort(), version = in.readUnsignedShort();
        if (magic != (STREAM_MAGIC & 0xffff) || version != STREAM_VERSION) throw new StreamCorruptedException("invalid stream header: " + Integer.toHexString(magic << 16 | version));
    }

    private int peek() throws IOException {
        if (ahead == -2) ahead = in.read();
        return ahead;
    }

    private int tag() throws IOException {
        int out = peek();
        ahead = -2;
        if (out < 0) throw new EOFException();
        return out;
    }

    public final Object readObject() throws IOException, ClassNotFoundException {
        if (in == null) return readObjectOverride();
        if (left > 0) throw new OptionalDataException(left, false);
        if (peek() == TC_BLOCKDATA || peek() == TC_BLOCKDATALONG) throw new OptionalDataException(1, false);
        if (peek() == TC_ENDBLOCKDATA) throw new OptionalDataException(0, true);
        depth++;
        try {
            Object out = any();
            if (depth == 1) {
                for (ObjectInputValidation check : checks) check.validateObject();
                checks.clear();
            }
            return out;
        } finally {
            depth--;
        }
    }

    protected Object readObjectOverride() throws IOException, ClassNotFoundException { return null; }
    public Object readUnshared() throws IOException, ClassNotFoundException { return readObject(); }

    private int keep(Object one) {
        seen.add(one);
        return seen.size() - 1;
    }

    private Object back() throws IOException {
        int number = in.readInt() - baseWireHandle;
        if (number < 0 || number >= seen.size()) throw new StreamCorruptedException("invalid handle value");
        return seen.get(number);
    }

    private Object any() throws IOException, ClassNotFoundException {
        int tag = tag();
        switch (tag) {
            case TC_NULL: return null;
            case TC_REFERENCE: return back();
            case TC_STRING: case TC_LONGSTRING: {
                Object text = text(tag);
                return swaps ? resolveObject(text) : text;
            }
            case TC_CLASSDESC: case TC_PROXYCLASSDESC: return describe(tag);
            case TC_CLASS: {
                ObjectStreamClass type = described();
                if (type.type == null) throw new ClassNotFoundException(type.name);
                keep(type.type);
                return type.type;
            }
            case TC_ARRAY: return array();
            case TC_ENUM: return constant();
            case TC_OBJECT: return object();
            case TC_RESET:
                seen.clear();
                return any();
            default: throw new StreamCorruptedException("invalid type code: " + Integer.toHexString(tag));
        }
    }

    private String text(int tag) throws IOException {
        long size = tag == TC_STRING ? in.readUnsignedShort() : in.readLong();
        if (size < 0 || size > 1 << 28) throw new StreamCorruptedException();
        byte[] all = new byte[(int) Math.min(size, 1 << 16)];
        StringBuilder out = new StringBuilder();
        int high = 0, more = 0;
        for (long at = 0; at < size; ) {
            int count = (int) Math.min(all.length, size - at);
            in.readFully(all, 0, count);
            at += count;
            for (int i = 0; i < count; i++) {
                int b = all[i] & 0xff;
                if (b < 0x80) out.append((char) b);
                else if (b < 0xc0) {
                    high = high << 6 | b & 63;
                    if (--more == 0) out.append((char) high);
                } else {
                    more = b < 0xe0 ? 1 : 2;
                    high = b < 0xe0 ? b & 31 : b & 15;
                }
            }
        }
        String text = out.toString();
        keep(text);
        return text;
    }

    private ObjectStreamClass described() throws IOException, ClassNotFoundException {
        int tag = tag();
        if (tag == TC_NULL) return null;
        if (tag == TC_REFERENCE) return (ObjectStreamClass) back();
        return describe(tag);
    }

    private ObjectStreamClass describe(int tag) throws IOException, ClassNotFoundException {
        if (tag != TC_CLASSDESC) throw new StreamCorruptedException("invalid type code: " + Integer.toHexString(tag));
        int number = keep(null);
        ObjectStreamClass out = readClassDescriptor();
        seen.set(number, out);
        Class<?> type = null;
        try {
            type = resolveClass(out);
        } catch (ClassNotFoundException e) {
            // Maybe nobody wants it.
        }
        rest();
        out.above = described();
        out.meet(type);
        return out;
    }

    protected ObjectStreamClass readClassDescriptor() throws IOException, ClassNotFoundException {
        ObjectStreamClass out = new ObjectStreamClass();
        out.name = in.readUTF();
        out.id = in.readLong();
        out.flags = in.readUnsignedByte();
        out.fields = new ObjectStreamField[in.readUnsignedShort()];
        for (int i = 0; i < out.fields.length; i++) {
            char type = (char) in.readUnsignedByte();
            String name = in.readUTF();
            if (type == 'L' || type == '[') any();
            out.fields[i] = new ObjectStreamField(name, type == 'L' || type == '[' ? Object.class : plainType(type));
        }
        return out;
    }

    private static Class<?> plainType(char type) throws IOException {
        switch (type) {
            case 'Z': return boolean.class;
            case 'B': return byte.class;
            case 'C': return char.class;
            case 'S': return short.class;
            case 'I': return int.class;
            case 'J': return long.class;
            case 'F': return float.class;
            case 'D': return double.class;
            default: throw new StreamCorruptedException("invalid field type " + type);
        }
    }

    protected Class<?> resolveClass(ObjectStreamClass type) throws IOException, ClassNotFoundException {
        for (Class<?> one : new Class<?>[] {boolean.class, byte.class, char.class, short.class, int.class, long.class, float.class, double.class, void.class}) if (one.getName().equals(type.getName())) return one;
        return Class.forName(type.getName());
    }

    protected Class<?> resolveProxyClass(String[] names) throws IOException, ClassNotFoundException { throw new ClassNotFoundException("proxy class"); }
    protected Object resolveObject(Object one) throws IOException { return one; }
    protected boolean enableResolveObject(boolean on) { boolean was = swaps; swaps = on; return was; }

    /** Goes over what an object has written by itself and nobody has read. */
    private void rest() throws IOException, ClassNotFoundException {
        for (;;) {
            for (; left > 0; left--) in.readByte();
            int tag = peek();
            if (tag == TC_ENDBLOCKDATA) {
                tag();
                return;
            }
            if (tag == TC_BLOCKDATA || tag == TC_BLOCKDATALONG) {
                tag();
                left = tag == TC_BLOCKDATA ? in.readUnsignedByte() : in.readInt();
            } else any();
        }
    }

    private Object plain(char type) throws IOException {
        switch (type) {
            case 'Z': return in.readBoolean();
            case 'B': return in.readByte();
            case 'C': return in.readChar();
            case 'S': return in.readShort();
            case 'I': return in.readInt();
            case 'J': return in.readLong();
            case 'F': return in.readFloat();
            default: return in.readDouble();
        }
    }

    private Object array() throws IOException, ClassNotFoundException {
        ObjectStreamClass type = described();
        int number = keep(null), count = in.readInt();
        if (type.type == null) throw new ClassNotFoundException(type.name);
        if (count < 0) throw new StreamCorruptedException();
        Class<?> part = type.type.getComponentType();
        Object out = java.lang.reflect.Array.newInstance(part, count);
        seen.set(number, out);
        if (out instanceof byte[]) {
            in.readFully((byte[]) out);
            return out;
        }
        char code = ObjectStreamField.signature(part).charAt(0);
        for (int i = 0; i < count; i++) java.lang.reflect.Array.set(out, i, part.isPrimitive() ? plain(code) : any());
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Object constant() throws IOException, ClassNotFoundException {
        ObjectStreamClass type = described();
        int number = keep(null);
        String name = (String) any();
        if (type.type == null) throw new ClassNotFoundException(type.name);
        try {
            Object out = Enum.valueOf((Class) type.type, name);
            seen.set(number, out);
            return out;
        } catch (IllegalArgumentException e) {
            throw new InvalidObjectException("enum constant " + name + " does not exist in " + type.name);
        }
    }

    private Object object() throws IOException, ClassNotFoundException {
        ObjectStreamClass type = described();
        int number = keep(null);
        if (type.type == null) throw new ClassNotFoundException(type.name);
        if (!Serializable.class.isAssignableFrom(type.type)) throw new InvalidClassException(type.name + "; class invalid for deserialization");
        Object was = now, out;
        ObjectStreamClass wasKind = kind;
        try {
            if (type.is(SC_EXTERNALIZABLE)) {
                java.lang.reflect.Constructor<?> maker = ObjectStreamClass.maker(type.type);
                if (maker == null) throw new InvalidClassException(type.name + "; no valid constructor");
                out = make(maker, null);
                seen.set(number, out);
                now = null;
                ((Externalizable) out).readExternal(this);
                if (type.is(SC_BLOCK_DATA)) rest();
            } else {
                try {
                    out = petrel.Members.allocate(type.type);
                } catch (InstantiationException e) {
                    throw new InvalidClassException(type.name + "; it cannot be made");
                }
                seen.set(number, out);
                // The first class above that knows nothing of streams begins as always.
                Class<?> first = type.type;
                while (first != null && Serializable.class.isAssignableFrom(first) && !ObjectStreamClass.lookupAny(first).holds) first = first.getSuperclass();
                if (first != null && first != Object.class) {
                    java.lang.reflect.Constructor<?> maker = null;
                    try {
                        maker = first.getDeclaredConstructor();
                    } catch (NoSuchMethodException e) {
                        throw new InvalidClassException(type.name + "; no valid constructor");
                    }
                    make(maker, out);
                }
                ArrayList<ObjectStreamClass> all = new ArrayList<>();
                for (ObjectStreamClass one = type; one != null; one = one.above) all.add(0, one);
                now = out;
                for (ObjectStreamClass one : all) level(one, out);
            }
        } finally {
            now = was;
            kind = wasKind;
        }
        Object other = ObjectStreamClass.instead(out, "readResolve");
        if (swaps) other = resolveObject(other);
        if (other != out) seen.set(number, other);
        return other;
    }

    /** Runs a constructor, on an object that is there already if there is one. */
    private static Object make(java.lang.reflect.Constructor<?> maker, Object on) throws IOException {
        try {
            maker.setAccessible(true);
            if (on == null) return maker.newInstance();
            maker.petrelRun(on);
            return on;
        } catch (ReflectiveOperationException e) {
            throw new IOException(e);
        }
    }

    private void level(ObjectStreamClass type, Object one) throws IOException, ClassNotFoundException {
        kind = type;
        boolean here = type.type != null && type.type.isInstance(one);
        if (!here) {
            values();
            if (type.is(SC_WRITE_METHOD)) rest();
            return;
        }
        if (type.holds) hold(one);
        else if (type.read != null) ObjectStreamClass.call(type.read, one, this);
        else defaultReadObject();
        if (type.is(SC_WRITE_METHOD)) rest();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void hold(Object one) throws IOException, ClassNotFoundException {
        int count = readInt();
        if (one instanceof java.util.SortedMap || one instanceof java.util.SortedSet || one instanceof java.util.PriorityQueue) {
            Comparator order = (Comparator) readObject();
            if (order != null) {
                try {
                    Class<?> type = one instanceof java.util.TreeMap ? java.util.TreeMap.class : one instanceof java.util.TreeSet ? java.util.TreeSet.class : java.util.PriorityQueue.class;
                    java.lang.reflect.Constructor<?> maker = type.getDeclaredConstructor(Comparator.class);
                    maker.setAccessible(true);
                    maker.petrelRun(one, order);
                } catch (ReflectiveOperationException e) {
                    throw new IOException(e);
                }
            }
        }
        if (one instanceof Map) for (int i = 0; i < count; i++) ((Map) one).put(readObject(), readObject());
        else for (int i = 0; i < count; i++) ((Collection) one).add(readObject());
    }

    private Values values() throws IOException, ClassNotFoundException {
        Values out = new Values(kind);
        for (ObjectStreamField field : kind.fields) out.map.put(field.getName(), field.isPrimitive() ? plain(field.getTypeCode()) : any());
        return out;
    }

    public void defaultReadObject() throws IOException, ClassNotFoundException {
        if (now == null) throw new NotActiveException("not in call to readObject");
        Object one = now;
        ObjectStreamClass type = kind;
        for (ObjectStreamField field : type.fields) {
            Object value = field.isPrimitive() ? plain(field.getTypeCode()) : any();
            if (field.field == null) continue;
            try {
                field.field.set(one, value);
            } catch (IllegalAccessException e) {
                throw new IOException(e);
            } catch (IllegalArgumentException e) {
                throw new ClassCastException("cannot assign instance of " + value.getClass().getName() + " to field " + type.name + "." + field.getName());
            }
        }
    }

    public GetField readFields() throws IOException, ClassNotFoundException {
        if (now == null) throw new NotActiveException("not in call to readObject");
        return values();
    }

    public void registerValidation(ObjectInputValidation check, int order) throws NotActiveException, InvalidObjectException {
        if (depth == 0) throw new NotActiveException("stream inactive");
        checks.add(check);
    }

    public int read() throws IOException { return data.read(); }
    public int read(byte[] out, int from, int count) throws IOException { return data.read(out, from, count); }
    public int available() throws IOException { return data.available(); }
    public void close() throws IOException { in.close(); }
    public boolean readBoolean() throws IOException { return data.readBoolean(); }
    public byte readByte() throws IOException { return data.readByte(); }
    public int readUnsignedByte() throws IOException { return data.readUnsignedByte(); }
    public char readChar() throws IOException { return data.readChar(); }
    public short readShort() throws IOException { return data.readShort(); }
    public int readUnsignedShort() throws IOException { return data.readUnsignedShort(); }
    public int readInt() throws IOException { return data.readInt(); }
    public long readLong() throws IOException { return data.readLong(); }
    public float readFloat() throws IOException { return data.readFloat(); }
    public double readDouble() throws IOException { return data.readDouble(); }
    public void readFully(byte[] out) throws IOException { data.readFully(out); }
    public void readFully(byte[] out, int from, int count) throws IOException { data.readFully(out, from, count); }
    public int skipBytes(int count) throws IOException { return data.skipBytes(count); }
    public String readUTF() throws IOException { return data.readUTF(); }

    @Deprecated public String readLine() throws IOException {
        StringBuilder out = new StringBuilder();
        int c = read();
        if (c < 0) return null;
        for (; c >= 0 && c != '\n'; c = read()) if (c != '\r') out.append((char) c);
        return out.toString();
    }
}
