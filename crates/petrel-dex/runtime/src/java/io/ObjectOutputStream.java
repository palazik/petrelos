// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Writes objects as the "Java Object Serialization Specification" has it. */
public class ObjectOutputStream extends OutputStream implements ObjectOutput, ObjectStreamConstants {
    public abstract static class PutField {
        public abstract void put(String name, boolean value);
        public abstract void put(String name, byte value);
        public abstract void put(String name, char value);
        public abstract void put(String name, short value);
        public abstract void put(String name, int value);
        public abstract void put(String name, long value);
        public abstract void put(String name, float value);
        public abstract void put(String name, double value);
        public abstract void put(String name, Object value);
        @Deprecated public abstract void write(ObjectOutput out) throws IOException;
    }

    private final class Values extends PutField {
        final HashMap<String, Object> map = new HashMap<>();
        private void keep(String name, Object value) {
            if (kind.getField(name) == null) throw new IllegalArgumentException("no such field " + name);
            map.put(name, value);
        }
        public void put(String name, boolean value) { keep(name, value); }
        public void put(String name, byte value) { keep(name, value); }
        public void put(String name, char value) { keep(name, value); }
        public void put(String name, short value) { keep(name, value); }
        public void put(String name, int value) { keep(name, value); }
        public void put(String name, long value) { keep(name, value); }
        public void put(String name, float value) { keep(name, value); }
        public void put(String name, double value) { keep(name, value); }
        public void put(String name, Object value) { keep(name, value); }
        public void write(ObjectOutput out) throws IOException { writeFields(); }
    }

    private final DataOutputStream out;
    /** Numbers and texts that an object writes by itself come in blocks. */
    private final ByteArrayOutputStream block = new ByteArrayOutputStream();
    private final DataOutputStream data = new DataOutputStream(block);
    private final IdentityHashMap<Object, Integer> seen = new IdentityHashMap<>();
    private int next = baseWireHandle, depth;
    private Object now;
    private ObjectStreamClass kind;
    private Values values;
    private boolean swaps;

    public ObjectOutputStream(OutputStream to) throws IOException {
        out = new DataOutputStream(to);
        writeStreamHeader();
    }

    protected ObjectOutputStream() throws IOException { out = null; }

    protected void writeStreamHeader() throws IOException {
        out.writeShort(STREAM_MAGIC);
        out.writeShort(STREAM_VERSION);
    }

    /** What has come together in the block goes out. */
    private void drainBlock() throws IOException {
        int size = block.size();
        if (size == 0) return;
        if (size < 256) {
            out.writeByte(TC_BLOCKDATA);
            out.writeByte(size);
        } else {
            out.writeByte(TC_BLOCKDATALONG);
            out.writeInt(size);
        }
        block.writeTo(out);
        block.reset();
    }

    private void remember(Object one) { seen.put(one, next++); }

    public final void writeObject(Object one) throws IOException {
        if (out == null) {
            writeObjectOverride(one);
            return;
        }
        drainBlock();
        depth++;
        try {
            write(one);
        } finally {
            depth--;
        }
    }

    protected void writeObjectOverride(Object one) throws IOException {}
    public void writeUnshared(Object one) throws IOException { writeObject(one); }

    private boolean again(Object one) throws IOException {
        Integer number = one == null ? null : seen.get(one);
        if (one == null) out.writeByte(TC_NULL);
        else if (number != null) {
            out.writeByte(TC_REFERENCE);
            out.writeInt(number);
        }
        return one == null || number != null;
    }

    private void write(Object one) throws IOException {
        if (again(one)) return;
        if (!(one instanceof Class) && !(one instanceof ObjectStreamClass)) {
            Object other = one;
            if (one instanceof Serializable && !(one instanceof String) && !(one instanceof Enum)) other = ObjectStreamClass.instead(one, "writeReplace");
            if (swaps && other != null) other = replaceObject(other);
            if (other != one) {
                one = other;
                if (again(one)) return;
            }
        }
        if (one instanceof Class) {
            out.writeByte(TC_CLASS);
            describe(ObjectStreamClass.lookupAny((Class<?>) one));
            remember(one);
        } else if (one instanceof ObjectStreamClass) {
            describe((ObjectStreamClass) one);
        } else if (one instanceof String) {
            text((String) one);
        } else if (one.getClass().isArray()) {
            array(one);
        } else if (one instanceof Enum) {
            out.writeByte(TC_ENUM);
            describe(ObjectStreamClass.lookupAny(((Enum<?>) one).getDeclaringClass()));
            remember(one);
            String name = ((Enum<?>) one).name();
            if (!again(name)) text(name);
        } else if (one instanceof Serializable) {
            object(one);
        } else {
            throw new NotSerializableException(one.getClass().getName());
        }
    }

    private static byte[] letters(String text) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c > 0 && c < 0x80) out.write(c);
            else {
                if (c < 0x800) out.write(0xc0 | c >> 6);
                else {
                    out.write(0xe0 | c >> 12);
                    out.write(0x80 | c >> 6 & 63);
                }
                out.write(0x80 | c & 63);
            }
        }
        return out.toByteArray();
    }

    private void text(String text) throws IOException {
        byte[] letters = letters(text);
        if (letters.length < 0x10000) {
            out.writeByte(TC_STRING);
            remember(text);
            out.writeShort(letters.length);
        } else {
            out.writeByte(TC_LONGSTRING);
            remember(text);
            out.writeLong(letters.length);
        }
        out.write(letters);
    }

    private void describe(ObjectStreamClass one) throws IOException {
        if (again(one)) return;
        out.writeByte(TC_CLASSDESC);
        remember(one);
        writeClassDescriptor(one);
        if (one.type != null) annotateClass(one.type);
        drainBlock();
        out.writeByte(TC_ENDBLOCKDATA);
        describe(one.above);
    }

    protected void writeClassDescriptor(ObjectStreamClass one) throws IOException {
        out.writeUTF(one.name);
        out.writeLong(one.id);
        out.writeByte(one.flags);
        out.writeShort(one.fields.length);
        for (ObjectStreamField field : one.fields) {
            out.writeByte(field.getTypeCode());
            out.writeUTF(field.getName());
            if (!field.isPrimitive()) {
                String type = field.getTypeString().intern();
                if (!again(type)) text(type);
            }
        }
    }

    private void plain(char type, Object value) throws IOException {
        switch (type) {
            case 'Z': out.writeBoolean(value != null && (Boolean) value); break;
            case 'C': out.writeChar(value == null ? 0 : (Character) value); break;
            case 'B': out.writeByte(value == null ? 0 : ((Number) value).intValue()); break;
            case 'S': out.writeShort(value == null ? 0 : ((Number) value).intValue()); break;
            case 'I': out.writeInt(value == null ? 0 : ((Number) value).intValue()); break;
            case 'J': out.writeLong(value == null ? 0 : ((Number) value).longValue()); break;
            case 'F': out.writeFloat(value == null ? 0 : ((Number) value).floatValue()); break;
            case 'D': out.writeDouble(value == null ? 0 : ((Number) value).doubleValue()); break;
        }
    }

    private void array(Object one) throws IOException {
        out.writeByte(TC_ARRAY);
        describe(ObjectStreamClass.lookupAny(one.getClass()));
        remember(one);
        int count = java.lang.reflect.Array.getLength(one);
        out.writeInt(count);
        if (one instanceof byte[]) {
            out.write((byte[]) one);
            return;
        }
        Class<?> part = one.getClass().getComponentType();
        char type = ObjectStreamField.signature(part).charAt(0);
        for (int i = 0; i < count; i++) {
            Object value = java.lang.reflect.Array.get(one, i);
            if (part.isPrimitive()) plain(type, value);
            else write(value);
        }
    }

    private void object(Object one) throws IOException {
        ObjectStreamClass type = ObjectStreamClass.lookupAny(one.getClass());
        out.writeByte(TC_OBJECT);
        describe(type);
        remember(one);
        Object was = now;
        ObjectStreamClass wasKind = kind;
        Values wasValues = values;
        now = one;
        try {
            if (type.is(SC_EXTERNALIZABLE)) {
                ((Externalizable) one).writeExternal(this);
                drainBlock();
                out.writeByte(TC_ENDBLOCKDATA);
                return;
            }
            level(type, one);
        } finally {
            now = was;
            kind = wasKind;
            values = wasValues;
        }
    }

    private void level(ObjectStreamClass type, Object one) throws IOException {
        if (type == null) return;
        level(type.above, one);
        kind = type;
        values = null;
        if (type.holds) hold(one);
        else if (type.write != null) ObjectStreamClass.call(type.write, one, this);
        else {
            defaultWriteObject();
            return;
        }
        drainBlock();
        out.writeByte(TC_ENDBLOCKDATA);
    }

    private void hold(Object one) throws IOException {
        if (one instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) one;
            writeInt(map.size());
            if (one instanceof java.util.SortedMap) writeObject(((java.util.SortedMap<?, ?>) one).comparator());
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                writeObject(entry.getKey());
                writeObject(entry.getValue());
            }
            return;
        }
        Object[] all = ((Collection<?>) one).toArray();
        writeInt(all.length);
        if (one instanceof java.util.SortedSet) writeObject(((java.util.SortedSet<?>) one).comparator());
        if (one instanceof java.util.PriorityQueue) writeObject(((java.util.PriorityQueue<?>) one).comparator());
        for (Object part : all) writeObject(part);
    }

    public void defaultWriteObject() throws IOException {
        if (now == null) throw new IOException("not in call to writeObject");
        drainBlock();
        for (ObjectStreamField field : kind.fields) {
            Object value = null;
            try {
                if (field.field != null) value = field.field.get(now);
            } catch (IllegalAccessException e) {
                throw new IOException(e);
            }
            if (field.isPrimitive()) plain(field.getTypeCode(), value);
            else write(value);
        }
    }

    public PutField putFields() throws IOException {
        if (now == null) throw new IOException("not in call to writeObject");
        if (values == null) values = new Values();
        return values;
    }

    public void writeFields() throws IOException {
        if (values == null) throw new IOException("no current PutField object");
        drainBlock();
        for (ObjectStreamField field : kind.fields) {
            Object value = values.map.get(field.getName());
            if (field.isPrimitive()) plain(field.getTypeCode(), value);
            else write(value);
        }
    }

    public void reset() throws IOException {
        if (depth != 0) throw new IOException("stream active");
        drainBlock();
        out.writeByte(TC_RESET);
        seen.clear();
        next = baseWireHandle;
    }

    public void useProtocolVersion(int version) throws IOException {}
    protected void annotateClass(Class<?> type) throws IOException {}
    protected void annotateProxyClass(Class<?> type) throws IOException {}
    protected Object replaceObject(Object one) throws IOException { return one; }
    protected boolean enableReplaceObject(boolean on) { boolean was = swaps; swaps = on; return was; }
    public void write(int value) throws IOException { data.write(value); }
    public void write(byte[] all) throws IOException { data.write(all, 0, all.length); }
    public void write(byte[] all, int from, int count) throws IOException { data.write(all, from, count); }
    public void writeBoolean(boolean value) throws IOException { data.writeBoolean(value); }
    public void writeByte(int value) throws IOException { data.writeByte(value); }
    public void writeShort(int value) throws IOException { data.writeShort(value); }
    public void writeChar(int value) throws IOException { data.writeChar(value); }
    public void writeInt(int value) throws IOException { data.writeInt(value); }
    public void writeLong(long value) throws IOException { data.writeLong(value); }
    public void writeFloat(float value) throws IOException { data.writeFloat(value); }
    public void writeDouble(double value) throws IOException { data.writeDouble(value); }
    public void writeBytes(String text) throws IOException { data.writeBytes(text); }
    public void writeChars(String text) throws IOException { data.writeChars(text); }
    public void writeUTF(String text) throws IOException { data.writeUTF(text); }
    protected void drain() throws IOException { drainBlock(); }

    public void flush() throws IOException {
        drainBlock();
        out.flush();
    }

    public void close() throws IOException {
        flush();
        out.close();
    }
}
