// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** What a stream of objects knows about a class: its own fields, and not those of the classes above it. */
public final class ObjectStreamClass implements Serializable {
    public static final ObjectStreamField[] NO_FIELDS = {};
    private static final HashMap<Class<?>, ObjectStreamClass> ALL = new HashMap<>();

    String name;
    long id;
    int flags;
    Class<?> type;
    ObjectStreamField[] fields = NO_FIELDS;
    ObjectStreamClass above;
    Method write, read, empty;
    /** A collection of our own library. What is in it is written, and not how it keeps that. */
    boolean holds;
    private ObjectStreamField[] known;

    ObjectStreamClass() {}

    public static ObjectStreamClass lookup(Class<?> type) { return Serializable.class.isAssignableFrom(type) ? lookupAny(type) : null; }

    public static ObjectStreamClass lookupAny(Class<?> type) {
        synchronized (ALL) {
            ObjectStreamClass out = ALL.get(type);
            if (out == null) ALL.put(type, out = new ObjectStreamClass(type));
            return out;
        }
    }

    private static Method method(Class<?> type, String name, Class<?>... takes) {
        try {
            Method out = type.getDeclaredMethod(name, takes);
            out.setAccessible(true);
            return out;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /** A method that gives another object for the one that is written or was read. It may come from above. */
    static Object instead(Object one, String name) throws IOException {
        for (Class<?> type = one.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            Method found = type.isArray() ? null : method(type, name);
            if (found != null && (type == one.getClass() || !Modifier.isPrivate(found.getModifiers()))) return call(found, one);
        }
        return one;
    }

    static Object call(Method method, Object on, Object... with) throws IOException {
        try {
            return method.invoke(on, with);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable why = e.getCause();
            if (why instanceof IOException) throw (IOException) why;
            if (why instanceof RuntimeException) throw (RuntimeException) why;
            if (why instanceof Error) throw (Error) why;
            throw new IOException(why);
        } catch (IllegalAccessException e) {
            throw new IOException(e);
        }
    }

    private ObjectStreamClass(Class<?> type) {
        this.type = type;
        name = type.getName();
        if (type.isEnum()) {
            flags = ObjectStreamConstants.SC_ENUM | ObjectStreamConstants.SC_SERIALIZABLE;
            return;
        }
        if (!Serializable.class.isAssignableFrom(type)) return;
        if (type.getSuperclass() != null) above = lookup(type.getSuperclass());
        if (type.isArray()) {
            flags = ObjectStreamConstants.SC_SERIALIZABLE;
            return;
        }
        if (Externalizable.class.isAssignableFrom(type)) {
            flags = ObjectStreamConstants.SC_EXTERNALIZABLE | ObjectStreamConstants.SC_BLOCK_DATA;
        } else {
            flags = ObjectStreamConstants.SC_SERIALIZABLE;
            holds = name.startsWith("java.util.") && (Collection.class.isAssignableFrom(type) || Map.class.isAssignableFrom(type)) && maker(type) != null;
            if (holds && above != null && above.holds) above = null;
            write = holds ? null : method(type, "writeObject", ObjectOutputStream.class);
            read = holds ? null : method(type, "readObject", ObjectInputStream.class);
            empty = holds ? null : method(type, "readObjectNoData");
            if (write != null || holds) flags |= ObjectStreamConstants.SC_WRITE_METHOD;
            if (!holds) fields = find(type);
        }
        Long own = (Long) constant(type, "serialVersionUID");
        if (own != null) id = own;
        else {
            // Only an app of its own reads what it has written, so the names of the fields are enough.
            id = name.hashCode();
            for (ObjectStreamField field : fields) id = id * 31 + field.toString().hashCode();
        }
    }

    static Constructor<?> maker(Class<?> type) {
        try {
            if (Modifier.isAbstract(type.getModifiers())) return null;
            Constructor<?> out = type.getDeclaredConstructor();
            out.setAccessible(true);
            return out;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static Object constant(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            if (!Modifier.isStatic(field.getModifiers())) return null;
            field.setAccessible(true);
            return field.get(null);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            return null;
        }
    }

    private static ObjectStreamField[] find(Class<?> type) {
        HashMap<String, Field> all = new HashMap<>();
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            all.put(field.getName(), field);
        }
        Object said = constant(type, "serialPersistentFields");
        ObjectStreamField[] out;
        if (said instanceof ObjectStreamField[]) {
            ObjectStreamField[] given = (ObjectStreamField[]) said;
            out = new ObjectStreamField[given.length];
            for (int i = 0; i < out.length; i++) {
                out[i] = new ObjectStreamField(given[i].getName(), given[i].getType());
                Field field = all.get(given[i].getName());
                if (field != null && field.getType() == given[i].getType()) out[i].field = field;
            }
        } else {
            ArrayList<ObjectStreamField> list = new ArrayList<>();
            for (Field field : all.values()) {
                if (Modifier.isTransient(field.getModifiers())) continue;
                ObjectStreamField one = new ObjectStreamField(field.getName(), field.getType());
                one.field = field;
                list.add(one);
            }
            out = list.toArray(NO_FIELDS);
        }
        java.util.Arrays.sort(out);
        return out;
    }

    /** Joins what a stream says about a class with the class that is here. */
    void meet(Class<?> type) throws InvalidClassException {
        this.type = type;
        if (type == null) return;
        ObjectStreamClass own = lookupAny(type);
        if (!type.isArray() && !type.isEnum() && own.flags != 0 && own.id != id) throw new InvalidClassException(name + "; local class incompatible: stream classdesc serialVersionUID = " + id + ", local class serialVersionUID = " + own.id);
        read = own.read;
        empty = own.empty;
        holds = own.holds;
        known = own.fields;
        for (ObjectStreamField field : fields) for (ObjectStreamField here : own.fields) if (here.getName().equals(field.getName()) && here.isPrimitive() == field.isPrimitive()) field.field = here.field;
    }

    boolean is(int flag) { return (flags & flag) != 0; }
    public String getName() { return name; }
    public long getSerialVersionUID() { return id; }
    public Class<?> forClass() { return type; }
    public ObjectStreamField[] getFields() { return fields.clone(); }

    public ObjectStreamField getField(String name) {
        for (ObjectStreamField field : fields) if (field.getName().equals(name)) return field;
        return null;
    }

    public String toString() { return name + ": static final long serialVersionUID = " + id + "L;"; }
}
