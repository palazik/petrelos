// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayList;

/** Fields and methods by name, as `java.lang.reflect` needs them. */
public final class Members {
    /** The machine refused a call, before any code of the app ran. */
    public static final class Refused extends RuntimeException {
        Refused(String message) {
            super(message);
        }
    }

    private Members() {}

    private static native int[] methods(Object type);
    private static native int fieldCount(Class<?> type);
    public static native String methodName(int number);
    public static native int methodFlags(int number);
    public static native Class<?> methodOwner(int number);
    public static native String methodShape(int number);
    public static native String fieldName(Class<?> type, int number);
    public static native String fieldType(Class<?> type, int number);
    public static native int fieldFlags(Class<?> type, int number);
    public static native Object getObject(Class<?> type, int number, Object from);
    public static native long getRaw(Class<?> type, int number, Object from);
    public static native void setObject(Class<?> type, int number, Object to, Object value);
    public static native void setRaw(Class<?> type, int number, Object to, long value);
    public static native Object allocate(Class<?> type) throws InstantiationException;
    public static native Object newArray(Class<?> type, int length);
    private static native Class<?> byName(String descriptor);
    private static native String signature(Class<?> type, int kind, int number);
    private static native long call(int number, Object object, Object[] args, boolean chosen);
    private static native Object callObject(int number, Object object, Object[] args, boolean chosen);

    static native String marks(Class<?> type, int kind, int number, int seen);
    public static native Class<?> proxyClass(String descriptor, Class<?>[] types);

    /** Something was called on an object that `Proxy` made. The machine comes here. */
    private static Object proxied(Object self, int number, long[] raw, Object[] refs) throws Throwable {
        Method method = new Method(number);
        Class<?>[] types = method.getParameterTypes();
        for (int i = 0; i < types.length; i++) {
            if (types[i].isPrimitive()) refs[i] = box(types[i] == long.class ? 'J' : types[i] == boolean.class ? 'Z' : Character.toUpperCase(types[i].getName().charAt(0)), raw[i]);
        }
        Object out;
        try {
            out = java.lang.reflect.Proxy.petrelHandler(self).invoke(self, method, refs.length == 0 ? null : refs);
        } catch (RuntimeException | Error plain) {
            throw plain;
        } catch (Throwable error) {
            for (Class<?> known : method.getExceptionTypes()) {
                if (known.isInstance(error)) throw error;
            }
            throw new java.lang.reflect.UndeclaredThrowableException(error);
        }
        Class<?> type = method.getReturnType();
        if (out != null && !type.isPrimitive()) type.cast(out);
        if (out == null && type.isPrimitive() && type != void.class) throw new NullPointerException(method + " returned null");
        return out;
    }

    private static long proxiedRaw(Object self, int number, long[] raw, Object[] refs) throws Throwable {
        String shape = methodShape(number);
        return raw(shape.charAt(shape.length() - 1), proxied(self, number, raw, refs));
    }

    public static Method[] methods(Class<?> type) {
        ArrayList<Method> out = new ArrayList<>();
        for (int number : methods((Object) type)) {
            if (!methodName(number).startsWith("<")) out.add(new Method(number));
        }
        return out.toArray(new Method[0]);
    }

    public static Method method(Class<?> type, String name, Class<?>[] types) {
        for (int number : methods((Object) type)) {
            if (!methodName(number).equals(name)) continue;
            Method method = new Method(number);
            if (method.takes(types) && !method.isBridge()) return method;
        }
        return null;
    }

    public static Constructor<?>[] constructors(Class<?> type) {
        ArrayList<Constructor<?>> out = new ArrayList<>();
        for (int number : methods((Object) type)) {
            if (methodName(number).equals("<init>")) out.add(new Constructor<Object>(number));
        }
        return out.toArray(new Constructor<?>[0]);
    }

    public static <T> Constructor<T> constructor(Class<T> type, Class<?>[] types) {
        for (int number : methods((Object) type)) {
            if (!methodName(number).equals("<init>")) continue;
            Constructor<T> made = new Constructor<T>(number);
            if (made.takes(types)) return made;
        }
        return null;
    }

    public static Field[] fields(Class<?> type) {
        Field[] out = new Field[fieldCount(type)];
        for (int i = 0; i < out.length; i++) out[i] = new Field(type, i);
        return out;
    }

    public static Class<?> type(String descriptor) {
        return byName(descriptor);
    }

    /** The classes between the brackets of a shape such as `(ILjava/lang/String;)V`. */
    public static Class<?>[] parameters(String shape) {
        ArrayList<Class<?>> out = new ArrayList<>();
        int i = 1;
        while (shape.charAt(i) != ')') {
            int start = i;
            while (shape.charAt(i) == '[') i++;
            i = shape.charAt(i) == 'L' ? shape.indexOf(';', i) + 1 : i + 1;
            out.add(type(shape.substring(start, i)));
        }
        return out.toArray(new Class<?>[0]);
    }

    public static Object box(char kind, long raw) {
        switch (kind) {
            case 'Z': return raw != 0;
            case 'B': return (byte) raw;
            case 'C': return (char) raw;
            case 'S': return (short) raw;
            case 'I': return (int) raw;
            case 'J': return raw;
            case 'F': return Float.intBitsToFloat((int) raw);
            case 'D': return Double.longBitsToDouble(raw);
            default: return null;
        }
    }

    public static long raw(char kind, Object value) {
        switch (kind) {
            case 'Z': return (Boolean) value ? 1 : 0;
            case 'C': return (Character) value;
            case 'F': return Float.floatToRawIntBits(((Number) value).floatValue());
            case 'D': return Double.doubleToRawLongBits(((Number) value).doubleValue());
            default: return value instanceof Character ? (Character) value : ((Number) value).longValue();
        }
    }

    public static Object invoke(int number, Object object, Object[] args, String shape) {
        Class<?>[] types = parameters(shape);
        int count = args == null ? 0 : args.length;
        if (count != types.length) {
            throw new Refused("Wrong number of arguments; expected " + types.length + ", got " + count);
        }
        for (int i = 0; i < count; i++) {
            boolean fits = types[i].isPrimitive() ? args[i] != null : args[i] == null || types[i].isInstance(args[i]);
            if (!fits) throw new Refused("argument " + (i + 1) + " should have type " + types[i].getName());
        }
        boolean chosen = !methodName(number).equals("<init>");
        char kind = shape.charAt(shape.indexOf(')') + 1);
        if (kind == 'L' || kind == '[') return callObject(number, object, args, chosen);
        return box(kind, call(number, object, args, chosen));
    }

    public static Type[] supertypes(Class<?> type) {
        String text = signature(type, 0, 0);
        return text.isEmpty() ? null : new Signature(text, type).supertypes();
    }

    public static TypeVariable<?>[] variables(Class<?> type) {
        String text = signature(type, 0, 0);
        return text.isEmpty() ? new TypeVariable<?>[0] : new Signature(text, type).variables();
    }

    public static Type fieldGeneric(Class<?> type, int number) {
        String text = signature(type, 1, number);
        return text.isEmpty() ? null : new Signature(text, type).type();
    }

    /** The types that a method takes, and then the one that it returns. */
    public static Type[] methodTypes(java.lang.reflect.GenericDeclaration owner, int number) {
        String text = signature(methodOwner(number), 2, number);
        return text.isEmpty() ? null : new Signature(text, owner).method();
    }
}
