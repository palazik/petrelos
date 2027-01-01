// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class ObjectStreamField implements Comparable<Object> {
    private final String name;
    private final Class<?> type;
    private int offset;
    java.lang.reflect.Field field;

    public ObjectStreamField(String name, Class<?> type) { this(name, type, false); }

    public ObjectStreamField(String name, Class<?> type, boolean unshared) {
        if (name == null) throw new NullPointerException();
        this.name = name;
        this.type = type;
    }

    public String getName() { return name; }
    public Class<?> getType() { return type; }
    public boolean isPrimitive() { return type.isPrimitive(); }
    public boolean isUnshared() { return false; }
    public int getOffset() { return offset; }
    protected void setOffset(int offset) { this.offset = offset; }
    public String getTypeString() { return isPrimitive() ? null : signature(type); }
    public char getTypeCode() { return signature(type).charAt(0); }

    static String signature(Class<?> type) {
        if (type.isArray()) return type.getName().replace('.', '/');
        if (!type.isPrimitive()) return "L" + type.getName().replace('.', '/') + ";";
        return type == int.class ? "I" : type == long.class ? "J" : type == boolean.class ? "Z" : type == byte.class ? "B" : type == char.class ? "C" : type == short.class ? "S" : type == float.class ? "F" : type == double.class ? "D" : "V";
    }

    public int compareTo(Object other) {
        ObjectStreamField o = (ObjectStreamField) other;
        return isPrimitive() != o.isPrimitive() ? isPrimitive() ? -1 : 1 : name.compareTo(o.name);
    }

    public String toString() { return getTypeCode() + " " + name; }
}
