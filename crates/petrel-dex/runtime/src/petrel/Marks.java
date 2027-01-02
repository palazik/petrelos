// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.lang.annotation.Annotation;
import java.lang.annotation.Inherited;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Annotations, which the machine writes down as a text. */
public final class Marks {
    public static final int CLASS = 0, FIELD = 1, METHOD = 2, PARAMETERS = 3;
    private static final Annotation[] NONE = {};
    private static final HashMap<Class<?>, Annotation[]> KNOWN = new HashMap<>();

    /** What a text says about one annotation. Its class may not be there. */
    private static final class Raw {
        String type;
        final LinkedHashMap<String, Object> values = new LinkedHashMap<>();
    }

    private final String text;
    private int at;

    private Marks(String text) { this.text = text; }

    private String word() {
        int mark = text.indexOf(':', at), size = Integer.parseInt(text.substring(at, mark));
        at = mark + 1 + size;
        return text.substring(mark + 1, at);
    }

    private Raw raw() {
        at++;
        Raw out = new Raw();
        out.type = word();
        while (text.charAt(at++) == '=') {
            String name = word();
            out.values.put(name, value());
        }
        return out;
    }

    private static Class<?> type(String descriptor) {
        return Members.type(descriptor);
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) private Object value() {
        char kind = text.charAt(at);
        if (kind == '@') return raw();
        at++;
        if (kind == 'N') return null;
        if (kind == '[') {
            ArrayList<Object> out = new ArrayList<>();
            while (text.charAt(at) != ']') out.add(value());
            at++;
            return out;
        }
        String word = word();
        if (kind == 's') return word;
        if (kind != 'c' && kind != 'e' && kind != 'm') return Members.box(kind, Long.parseLong(word));
        String name = kind == 'c' ? null : word(), shape = kind == 'c' ? null : word();
        try {
            Class<?> type = type(word);
            if (kind == 'c') return type;
            if (kind == 'e') return Enum.valueOf((Class) type, name);
            Class<?>[] types = Members.parameters(shape);
            return name.equals("<init>") ? Members.constructor(type, types) : Members.method(type, name, types);
        } catch (Exception | LinkageError missing) {
            return new TypeNotPresentException(word.substring(1, word.length() - 1).replace('/', '.'), missing);
        }
    }

    private static ArrayList<Raw> read(Class<?> type, int kind, int number, int seen) {
        Marks marks = new Marks(Members.marks(type, kind, number, seen));
        ArrayList<Raw> out = new ArrayList<>();
        while (marks.at < marks.text.length()) out.add(marks.raw());
        return out;
    }

    private static Annotation[] made(ArrayList<Raw> all) {
        ArrayList<Annotation> out = new ArrayList<>();
        for (Raw raw : all) {
            Annotation made = made(raw);
            if (made != null) out.add(made);
        }
        return out.toArray(NONE);
    }

    private static Annotation made(Raw raw) {
        Class<?> type;
        try {
            type = type(raw.type);
        } catch (Exception | LinkageError missing) {
            return null;
        }
        if (!type.isAnnotation()) return null;
        LinkedHashMap<String, Object> values = new LinkedHashMap<>();
        Map<?, ?> defaults = defaults(type);
        for (Method method : type.getDeclaredMethods()) {
            String name = method.getName();
            if (method.getParameterCount() > 0 || java.lang.reflect.Modifier.isStatic(method.getModifiers())) continue;
            Object value = raw.values.containsKey(name) ? raw.values.get(name) : defaults.get(name);
            if (value != null) values.put(name, fit(value, method.getReturnType()));
        }
        return (Annotation) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, new Mark(type, values));
    }

    private static Map<?, ?> defaults(Class<?> type) {
        Object all = system(type, CLASS, 0, "AnnotationDefault", "value");
        return all instanceof Raw ? ((Raw) all).values : new HashMap<String, Object>();
    }

    /** A value as the type that it has in the class of the annotation. */
    private static Object fit(Object value, Class<?> type) {
        if (value instanceof Raw) return made((Raw) value);
        if (!(value instanceof ArrayList) || !type.isArray()) return value;
        ArrayList<?> list = (ArrayList<?>) value;
        Class<?> part = type.getComponentType();
        Object out = Array.newInstance(part, list.size());
        for (int i = 0; i < list.size(); i++) {
            Object one = fit(list.get(i), part);
            if (one instanceof TypeNotPresentException) return one;
            Array.set(out, i, one);
        }
        return out;
    }

    /** Something that the compiler left for the machine, or null. */
    private static Object system(Class<?> type, int kind, int number, String name, String value) {
        for (Raw raw : read(type, kind, number, 2)) {
            if (raw.type.length() == name.length() + 20 && raw.type.startsWith(name, 19)) return raw.values.containsKey(value) ? raw.values.get(value) : raw;
        }
        return null;
    }

    public static Annotation[] of(Class<?> type, int kind, int number) { return made(read(type, kind, number, 1)); }

    public static synchronized Annotation[] own(Class<?> type) {
        Annotation[] known = KNOWN.get(type);
        if (known == null) KNOWN.put(type, known = of(type, CLASS, 0));
        return known.length == 0 ? known : known.clone();
    }

    /** With those that are passed on to the classes below. */
    public static Annotation[] all(Class<?> type) {
        Annotation[] own = own(type);
        Class<?> above = type.getSuperclass();
        if (above == null || above == Object.class) return own;
        ArrayList<Annotation> out = new ArrayList<>(Arrays.asList(own));
        for (Annotation mark : all(above)) {
            boolean known = !mark.annotationType().isAnnotationPresent(Inherited.class);
            for (Annotation other : own) known |= other.annotationType() == mark.annotationType();
            if (!known) out.add(mark);
        }
        return out.toArray(NONE);
    }

    public static Annotation[][] parameters(Class<?> type, int number, int count) {
        Annotation[][] out = new Annotation[count][];
        Marks marks = new Marks(Members.marks(type, PARAMETERS, number, 1));
        ArrayList<Annotation[]> found = new ArrayList<>();
        while (marks.at < marks.text.length()) {
            marks.at++;
            ArrayList<Raw> one = new ArrayList<>();
            while (marks.text.charAt(marks.at) != ']') one.add(marks.raw());
            marks.at++;
            found.add(made(one));
        }
        // Parameters that the compiler added in front have none.
        for (int i = 0; i < count; i++) {
            int from = i - (count - found.size());
            out[i] = from >= 0 && from < found.size() ? found.get(from) : NONE;
        }
        return out;
    }

    public static Object byDefault(Class<?> type, Method method) {
        Object value = type.isAnnotation() ? defaults(type).get(method.getName()) : null;
        return value == null ? null : fit(value, method.getReturnType());
    }

    private static Class<?>[] classes(Object list) {
        if (!(list instanceof ArrayList)) return new Class<?>[0];
        ArrayList<Class<?>> out = new ArrayList<>();
        for (Object one : (ArrayList<?>) list) {
            if (one instanceof Class) out.add((Class<?>) one);
        }
        return out.toArray(new Class<?>[0]);
    }

    public static Class<?>[] thrown(Class<?> type, int number) { return classes(system(type, METHOD, number, "Throws", "value")); }
    public static Class<?>[] members(Class<?> type) { return classes(system(type, CLASS, 0, "MemberClasses", "value")); }

    /** The name that an inner class has in the source, "" if it has none, and null for a class that is not an inner one. */
    public static String innerName(Class<?> type) {
        for (Raw raw : read(type, CLASS, 0, 2)) {
            if (raw.type.equals("Ldalvik/annotation/InnerClass;")) return raw.values.get("name") == null ? "" : raw.values.get("name").toString();
        }
        return null;
    }

    /** What the source says about an inner class, -1 if there is nothing. */
    public static int innerFlags(Class<?> type) {
        Object flags = system(type, CLASS, 0, "InnerClass", "accessFlags");
        return flags instanceof Integer ? (Integer) flags : -1;
    }

    /** The class, the method or the constructor around a class. */
    public static Object around(Class<?> type) {
        Object found = system(type, CLASS, 0, "EnclosingClass", "value");
        if (found == null) found = system(type, CLASS, 0, "EnclosingMethod", "value");
        return found instanceof Class || found instanceof java.lang.reflect.Executable ? found : null;
    }

    private static final class Mark implements InvocationHandler {
        private final Class<?> type;
        private final LinkedHashMap<String, Object> values;

        Mark(Class<?> type, LinkedHashMap<String, Object> values) {
            this.type = type;
            this.values = values;
        }

        public Object invoke(Object self, Method method, Object[] args) {
            String name = method.getName();
            if (args != null && args.length > 0) return name.equals("equals") && same(args[0]);
            if (values.containsKey(name)) {
                Object value = values.get(name);
                if (value instanceof RuntimeException) throw (RuntimeException) value;
                if (value == null || !value.getClass().isArray() || Array.getLength(value) == 0) return value;
                Object copy = Array.newInstance(value.getClass().getComponentType(), Array.getLength(value));
                System.arraycopy(value, 0, copy, 0, Array.getLength(value));
                return copy;
            }
            if (name.equals("annotationType")) return type;
            if (name.equals("toString")) return toString();
            if (name.equals("hashCode")) return hashCode();
            throw new java.lang.annotation.IncompleteAnnotationException(type.getName() + " missing element " + name);
        }

        private boolean same(Object other) {
            if (!type.isInstance(other)) return false;
            InvocationHandler handler = Proxy.isProxyClass(other.getClass()) ? Proxy.getInvocationHandler(other) : null;
            if (!(handler instanceof Mark)) return false;
            Mark mark = (Mark) handler;
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                if (!Arrays.deepEquals(new Object[] {entry.getValue()}, new Object[] {mark.values.get(entry.getKey())})) return false;
            }
            return true;
        }

        public int hashCode() {
            int out = 0;
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                Object value = entry.getValue();
                int hash = value == null ? 0 : value.getClass().isArray() ? Arrays.deepHashCode(new Object[] {value}) - 31 : value.hashCode();
                out += 127 * entry.getKey().hashCode() ^ hash;
            }
            return out;
        }

        public String toString() {
            StringBuilder out = new StringBuilder("@").append(type.getCanonicalName()).append('(');
            boolean alone = values.size() == 1 && values.containsKey("value");
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                if (out.charAt(out.length() - 1) != '(') out.append(", ");
                if (!alone) out.append(entry.getKey()).append('=');
                write(out, entry.getValue());
            }
            return out.append(')').toString();
        }

        private static void write(StringBuilder out, Object value) {
            if (value != null && value.getClass().isArray()) {
                out.append('{');
                for (int i = 0; i < Array.getLength(value); i++) write(i > 0 ? out.append(", ") : out, Array.get(value, i));
                out.append('}');
            } else if (value instanceof String) {
                out.append('"').append(((String) value).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")).append('"');
            } else if (value instanceof Character) {
                out.append('\'').append(value).append('\'');
            } else if (value instanceof Class) {
                out.append(((Class<?>) value).getCanonicalName()).append(".class");
            } else if (value instanceof Enum) {
                out.append(((Enum<?>) value).name());
            } else if (value instanceof Byte) {
                out.append("(byte)0x").append(Integer.toHexString((Byte) value & 255 | 256).substring(1));
            } else {
                out.append(value).append(value instanceof Long ? "L" : value instanceof Float ? "f" : "");
            }
        }
    }
}
