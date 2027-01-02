// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayList;
import petrel.Marks;
import petrel.Members;

/** A class as an object. All that is known about it is asked from the machine. */
public final class Class<T> implements java.io.Serializable, Type, java.lang.reflect.AnnotatedElement,
        java.lang.reflect.GenericDeclaration {
    private Class() {}

    public native String getName();
    public native boolean isInstance(Object object);
    public native boolean isAssignableFrom(Class<?> other);
    private native int flags();
    private native Class<?> part();
    private native Class<? super T> above();
    private native Class<?>[] interfaces();
    private native String descriptor();
    private native void ready();
    private static native Class<?> byName(String descriptor);

    static Class<?> primitive(String descriptor) {
        return byName(descriptor);
    }

    public static Class<?> forName(String name) throws ClassNotFoundException {
        return forName(name, true, null);
    }

    public static Class<?> forName(String name, boolean ready, ClassLoader loader) throws ClassNotFoundException {
        String path = name.replace('.', '/');
        Class<?> found = byName(path.startsWith("[") ? path : "L" + path + ";");
        if (ready && !found.isArray()) found.ready();
        return found;
    }

    public String toString() {
        return (isInterface() ? "interface " : isPrimitive() ? "" : "class ") + getName();
    }

    public int getModifiers() {
        if (isArray()) {
            Class<?> part = this;
            while (part.isArray()) part = part.part();
            return part.getModifiers() & 7 | Modifier.FINAL | Modifier.ABSTRACT;
        }
        int source = Marks.innerFlags(this);
        return (source < 0 ? flags() : source) & 0xffff & ~0x20;
    }

    public boolean isArray() { return part() != null; }
    public boolean isPrimitive() { return descriptor().length() == 1; }
    public boolean isInterface() { return (flags() & Modifier.INTERFACE) != 0; }
    public boolean isEnum() { return (flags() & 0x4000) != 0 && getSuperclass() == Enum.class; }
    public boolean isAnnotation() { return (flags() & 0x2000) != 0; }
    public boolean isSynthetic() { return (flags() & 0x1000) != 0; }
    public boolean isAnonymousClass() { return "".equals(Marks.innerName(this)); }
    public boolean isLocalClass() { return Marks.around(this) instanceof java.lang.reflect.Executable && !isAnonymousClass(); }
    public boolean isMemberClass() { return getDeclaringClass() != null; }
    public Class<?> getComponentType() { return part(); }
    public Class<? super T> getSuperclass() { return isInterface() || isPrimitive() ? null : above(); }
    public Class<?>[] getInterfaces() { return interfaces(); }
    public ClassLoader getClassLoader() { return ClassLoader.getSystemClassLoader(); }
    public boolean desiredAssertionStatus() { return false; }
    public Package getPackage() { return new Package(getPackageName()); }

    public String getPackageName() {
        String name = getName();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(0, dot);
    }

    public String getSimpleName() {
        if (isArray()) return part().getSimpleName() + "[]";
        String name = Marks.innerName(this);
        return name != null ? name : getName().substring(getName().lastIndexOf('.') + 1);
    }

    public String getCanonicalName() {
        if (isArray()) {
            String part = part().getCanonicalName();
            return part == null ? null : part + "[]";
        }
        String inner = Marks.innerName(this);
        if (inner == null) return getName();
        Object around = Marks.around(this);
        String outer = around instanceof Class ? ((Class<?>) around).getCanonicalName() : null;
        return inner.isEmpty() || outer == null ? null : outer + "." + inner;
    }

    public String getTypeName() {
        return isArray() ? part().getTypeName() + "[]" : getName();
    }

    public Class<?> getDeclaringClass() {
        Object around = Marks.around(this);
        return around instanceof Class && !isAnonymousClass() ? (Class<?>) around : null;
    }

    public Class<?> getEnclosingClass() {
        Object around = Marks.around(this);
        return around instanceof java.lang.reflect.Executable ? ((java.lang.reflect.Executable) around).getDeclaringClass() : (Class<?>) around;
    }

    public Method getEnclosingMethod() {
        Object around = Marks.around(this);
        return around instanceof Method ? (Method) around : null;
    }

    public Constructor<?> getEnclosingConstructor() {
        Object around = Marks.around(this);
        return around instanceof Constructor ? (Constructor<?>) around : null;
    }

    @SuppressWarnings("unchecked")
    public T cast(Object object) {
        if (object != null && !isInstance(object)) {
            throw new ClassCastException(object.getClass().getName() + " cannot be cast to " + getName());
        }
        return (T) object;
    }

    @SuppressWarnings("unchecked")
    public <U> Class<? extends U> asSubclass(Class<U> type) {
        if (!type.isAssignableFrom(this)) throw new ClassCastException(getName());
        return (Class<? extends U>) this;
    }

    @SuppressWarnings("unchecked")
    public T[] getEnumConstants() {
        if (!isEnum()) return null;
        try {
            return (T[]) getDeclaredMethod("values").invoke(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    public T newInstance() throws InstantiationException, IllegalAccessException {
        try {
            return getDeclaredConstructor().newInstance();
        } catch (NoSuchMethodException e) {
            throw new InstantiationException(getName() + " has no zero argument constructor");
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw petrel.Sneak.up(e.getCause());
        }
    }

    public Method[] getDeclaredMethods() {
        return Members.methods(this);
    }

    public Method[] getMethods() {
        ArrayList<Method> all = new ArrayList<>();
        collect(this, all);
        return all.toArray(new Method[0]);
    }

    private static void collect(Class<?> type, ArrayList<Method> all) {
        if (type == null) return;
        for (Method method : type.getDeclaredMethods()) {
            if (!Modifier.isPublic(method.getModifiers())) continue;
            boolean known = false;
            for (Method other : all) known |= other.replaces(method);
            if (!known) all.add(method);
        }
        collect(type.getSuperclass(), all);
        for (Class<?> other : type.getInterfaces()) collect(other, all);
    }

    public Method getDeclaredMethod(String name, Class<?>... types) throws NoSuchMethodException {
        Method found = Members.method(this, name, types);
        if (found == null) throw new NoSuchMethodException(getName() + "." + name);
        return found;
    }

    public Method getMethod(String name, Class<?>... types) throws NoSuchMethodException {
        Method found = search(this, name, types);
        if (found == null) throw new NoSuchMethodException(getName() + "." + name);
        return found;
    }

    private static Method search(Class<?> type, String name, Class<?>[] types) {
        for (Class<?> next = type; next != null; next = next.getSuperclass()) {
            Method found = Members.method(next, name, types);
            if (found != null && Modifier.isPublic(found.getModifiers())) return found;
        }
        for (Class<?> next = type; next != null; next = next.getSuperclass()) {
            for (Class<?> other : next.getInterfaces()) {
                Method found = search(other, name, types);
                if (found != null) return found;
            }
        }
        return null;
    }

    public Constructor<?>[] getDeclaredConstructors() {
        return Members.constructors(this);
    }

    public Constructor<?>[] getConstructors() {
        ArrayList<Constructor<?>> all = new ArrayList<>();
        for (Constructor<?> one : getDeclaredConstructors()) {
            if (Modifier.isPublic(one.getModifiers())) all.add(one);
        }
        return all.toArray(new Constructor<?>[0]);
    }

    public Constructor<T> getDeclaredConstructor(Class<?>... types) throws NoSuchMethodException {
        Constructor<T> found = Members.constructor(this, types);
        if (found == null) throw new NoSuchMethodException(getName() + ".<init>");
        return found;
    }

    public Constructor<T> getConstructor(Class<?>... types) throws NoSuchMethodException {
        Constructor<T> found = getDeclaredConstructor(types);
        if (!Modifier.isPublic(found.getModifiers())) throw new NoSuchMethodException(getName() + ".<init>");
        return found;
    }

    public Field[] getDeclaredFields() {
        return Members.fields(this);
    }

    public Field[] getFields() {
        ArrayList<Field> all = new ArrayList<>();
        for (Class<?> next = this; next != null; next = next.getSuperclass()) {
            for (Field field : next.getDeclaredFields()) {
                if (Modifier.isPublic(field.getModifiers())) all.add(field);
            }
        }
        for (Class<?> other : getInterfaces()) {
            for (Field field : other.getFields()) all.add(field);
        }
        return all.toArray(new Field[0]);
    }

    public Field getDeclaredField(String name) throws NoSuchFieldException {
        for (Field field : getDeclaredFields()) {
            if (field.getName().equals(name)) return field;
        }
        throw new NoSuchFieldException(name);
    }

    public Field getField(String name) throws NoSuchFieldException {
        for (Field field : getFields()) {
            if (field.getName().equals(name)) return field;
        }
        throw new NoSuchFieldException(name);
    }

    public Type getGenericSuperclass() {
        Type[] types = Members.supertypes(this);
        return types == null ? getSuperclass() : types[0];
    }

    public Type[] getGenericInterfaces() {
        Type[] types = Members.supertypes(this);
        if (types == null) return getInterfaces();
        Type[] out = new Type[types.length - 1];
        System.arraycopy(types, 1, out, 0, out.length);
        return out;
    }

    public TypeVariable<?>[] getTypeParameters() {
        return Members.variables(this);
    }

    public Annotation[] getAnnotations() { return Marks.all(this); }
    public Annotation[] getDeclaredAnnotations() { return Marks.own(this); }
    public <A extends Annotation> A getAnnotation(Class<A> type) { return java.lang.reflect.AnnotatedElement.petrelFind(Marks.all(this), type); }
    public boolean isAnnotationPresent(Class<? extends Annotation> type) { return getAnnotation(type) != null; }

    public Class<?>[] getDeclaredClasses() { return Marks.members(this); }

    public Class<?>[] getClasses() {
        ArrayList<Class<?>> all = new ArrayList<>();
        for (Class<?> next = this; next != null; next = next.getSuperclass()) {
            for (Class<?> member : next.getDeclaredClasses()) {
                if (Modifier.isPublic(member.getModifiers())) all.add(member);
            }
        }
        return all.toArray(new Class<?>[0]);
    }

    public java.io.InputStream getResourceAsStream(String name) {
        if (!name.startsWith("/")) name = getPackageName().replace('.', '/') + "/" + name;
        return getClassLoader().getResourceAsStream(name.substring(name.startsWith("/") ? 1 : 0));
    }

    public java.net.URL getResource(String name) { return null; }
}
