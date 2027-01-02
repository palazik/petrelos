// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import petrel.Members;

public final class Field extends AccessibleObject implements Member {
    private final Class<?> owner;
    private final int number;

    public Field(Class<?> owner, int number) {
        this.owner = owner;
        this.number = number;
    }

    java.lang.annotation.Annotation[] petrelMarks() { return petrel.Marks.of(owner, petrel.Marks.FIELD, number); }
    public Class<?> getDeclaringClass() { return owner; }
    public int petrelNumber() { return number; }
    public String getName() { return Members.fieldName(owner, number); }
    public int getModifiers() { return Members.fieldFlags(owner, number) & 0xffff; }
    public boolean isSynthetic() { return (getModifiers() & 0x1000) != 0; }
    public boolean isEnumConstant() { return (getModifiers() & 0x4000) != 0; }
    public Class<?> getType() { return Members.type(Members.fieldType(owner, number)); }
    public int hashCode() { return owner.hashCode() * 31 + number; }
    public String toString() { return getType().getName() + " " + owner.getName() + "." + getName(); }

    public boolean equals(Object other) {
        return other instanceof Field && ((Field) other).owner == owner && ((Field) other).number == number;
    }

    public Type getGenericType() {
        Type type = Members.fieldGeneric(owner, number);
        return type == null ? getType() : type;
    }

    private Object from(Object object) {
        if (object == null && !Modifier.isStatic(getModifiers())) throw new NullPointerException("null receiver");
        return object;
    }

    public Object get(Object object) throws IllegalAccessException {
        String type = Members.fieldType(owner, number);
        if (type.length() > 1) return Members.getObject(owner, number, from(object));
        return Members.box(type.charAt(0), Members.getRaw(owner, number, from(object)));
    }

    public void set(Object object, Object value) throws IllegalAccessException {
        String type = Members.fieldType(owner, number);
        if (type.length() > 1) {
            if (value != null && !getType().isInstance(value)) {
                throw new IllegalArgumentException("field " + getName() + " has type " + getType().getName());
            }
            Members.setObject(owner, number, from(object), value);
        } else {
            Members.setRaw(owner, number, from(object), Members.raw(type.charAt(0), value));
        }
    }

    public int getInt(Object object) throws IllegalAccessException { return ((Number) get(object)).intValue(); }
    public long getLong(Object object) throws IllegalAccessException { return ((Number) get(object)).longValue(); }
    public float getFloat(Object object) throws IllegalAccessException { return ((Number) get(object)).floatValue(); }
    public double getDouble(Object object) throws IllegalAccessException { return ((Number) get(object)).doubleValue(); }
    public boolean getBoolean(Object object) throws IllegalAccessException { return (Boolean) get(object); }
    public void setInt(Object object, int value) throws IllegalAccessException { set(object, value); }
    public void setLong(Object object, long value) throws IllegalAccessException { set(object, value); }
    public void setFloat(Object object, float value) throws IllegalAccessException { set(object, value); }
    public void setBoolean(Object object, boolean value) throws IllegalAccessException { set(object, value); }
}
