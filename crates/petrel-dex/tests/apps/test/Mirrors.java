// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.lang.annotation.*;
import java.lang.reflect.*;
import java.util.*;

/** Annotations, objects that are made from interfaces, and what classes know of each other. */
@Mirrors.Named(value = "outside", list = {1, 2}, kind = ElementType.FIELD)
@Mirrors.Passed
public class Mirrors implements Runnable {
    @Retention(RetentionPolicy.RUNTIME)
    public @interface Named {
        String value() default "none";
        int[] list() default {};
        long big() default 1L << 40;
        double part() default 0.5;
        float small() default -1.25f;
        char sign() default 'x';
        byte bits() default -2;
        boolean on() default true;
        Class<?> type() default String.class;
        ElementType kind() default ElementType.METHOD;
        One one() default @One("a \"b\"");
        String[] names() default {"p", "q"};
    }

    @Retention(RetentionPolicy.RUNTIME) @Repeatable(Many.class) public @interface One { String value(); }
    @Retention(RetentionPolicy.RUNTIME) public @interface Many { One[] value(); }
    @Retention(RetentionPolicy.RUNTIME) @Inherited public @interface Passed {}
    @Retention(RetentionPolicy.CLASS) public @interface Hidden {}

    static class Below extends Mirrors {
        @One("field") @Hidden public int field;
        @One("first") @One("second") public void twice(@One("p") int a, String b, @Named @Passed long c) throws java.io.IOException, IllegalStateException {}
        @Deprecated protected static void plain() {}
        @One("made") Below(@Passed int a) {}
    }

    interface Base { String hello(String name); default int twice(int a) { return 2 * a; } }
    interface Calls extends Base, Comparable<String> {
        long add(int a, long b, double c, float d, boolean e, char f, byte g, short h);
        void nothing();
        int[] list(int[] of, String[][] names);
        float half(float a);
        boolean fails(int how) throws java.io.IOException;
    }

    private final StringBuilder out = new StringBuilder();

    private void say(Object text) { out.append(text).append('\n'); }

    private static String sorted(Annotation[] all) {
        String[] out = new String[all.length];
        for (int i = 0; i < out.length; i++) out[i] = all[i].annotationType().getSimpleName();
        Arrays.sort(out);
        return Arrays.toString(out);
    }

    private void marks() throws Exception {
        Named named = Mirrors.class.getAnnotation(Named.class);
        say(named.value() + Arrays.toString(named.list()) + named.big() + " " + named.part() + " " + named.small() + named.sign() + named.bits() + named.on() + named.type() + named.kind() + named.one() + Arrays.toString(named.names()));
        say(named.annotationType() + " " + named.equals(Mirrors.class.getAnnotation(Named.class)) + " " + (named.hashCode() == Mirrors.class.getAnnotation(Named.class).hashCode()) + " " + named.equals("x") + " " + (named instanceof Annotation));
        named.list()[0] = 7;
        say(named.list()[0] + " " + Below.class.getAnnotation(Named.class) + " " + Below.class.getAnnotation(Passed.class) + " " + sorted(Below.class.getAnnotations()) + sorted(Below.class.getDeclaredAnnotations()));
        say(Below.class.getField("field").getAnnotation(One.class) + sorted(Below.class.getField("field").getAnnotations()));
        Method twice = Below.class.getMethod("twice", int.class, String.class, long.class);
        say(sorted(twice.getAnnotations()) + Arrays.toString(twice.getAnnotationsByType(One.class)) + twice.getAnnotation(Many.class));
        for (Annotation[] of : twice.getParameterAnnotations()) say(sorted(of));
        say(Arrays.toString(twice.getExceptionTypes()) + Below.class.getDeclaredMethod("plain").isAnnotationPresent(Deprecated.class));
        Constructor<?> made = Below.class.getDeclaredConstructors()[0];
        say(made.getAnnotation(One.class).value() + sorted(made.getParameterAnnotations()[0]) + Named.class.getMethod("part").getDefaultValue() + One.class.getMethod("value").getDefaultValue());
        say(One.class.getAnnotation(Retention.class).value() + " " + One.class.isAnnotation() + Arrays.toString(Passed.class.getInterfaces()));
    }

    private static String about(Class<?> type) {
        return type.getName() + " " + type.getSimpleName() + " " + type.getCanonicalName() + " " + type.getDeclaringClass() + " " + type.getEnclosingClass() + " " + type.getEnclosingMethod()
                + " " + type.isAnonymousClass() + type.isLocalClass() + type.isMemberClass() + " " + Modifier.toString(type.getModifiers());
    }

    private void classes() {
        class Here {}
        Object none = new Object() {};
        for (Class<?> type : new Class<?>[] {Mirrors.class, Below.class, Calls.class, Here.class, none.getClass(), Map.Entry.class, int.class, String[].class, Below[][].class}) say(about(type));
        ArrayList<String> names = new ArrayList<>();
        for (Class<?> type : Mirrors.class.getDeclaredClasses()) names.add(type.getSimpleName());
        Collections.sort(names);
        say(names);
    }

    private void proxies() throws Exception {
        InvocationHandler handler = (self, method, args) -> {
            say(method.getDeclaringClass().getSimpleName() + "." + method.getName() + " " + (args == null ? "-" : Arrays.deepToString(args)));
            switch (method.getName()) {
                case "add": return (Integer) args[0] + (Long) args[1];
                case "hello": return "Hello " + args[0];
                case "twice": return 5;
                case "compareTo": return -1;
                case "hashCode": return 99;
                case "equals": return self == args[0];
                case "toString": return "I am one";
                case "list": return args[0];
                case "half": return (Float) args[0] / 2;
                case "fails":
                    if (args[0].equals(0)) throw new java.io.IOException("known");
                    if (args[0].equals(1)) throw new InterruptedException("unknown");
                    return args[0].equals(2) ? null : "text";
                default: return null;
            }
        };
        Calls calls = (Calls) Proxy.newProxyInstance(Mirrors.class.getClassLoader(), new Class<?>[] {Calls.class}, handler);
        say(calls.add(1, 1L << 33, 2.5, 1.5f, true, 'z', (byte) -3, (short) 300));
        say(calls.hello("you") + calls.twice(8) + calls.compareTo("b") + calls.hashCode() + calls.equals(calls) + calls.equals(null) + calls + calls.list(new int[] {4}, new String[][] {{"n"}, null}).length + calls.half(3));
        calls.nothing();
        for (int how = 0; how < 4; how++) {
            try {
                say(calls.fails(how));
            } catch (Exception e) {
                say(e.getClass().getName() + " " + (e.getCause() == null ? "" : e.getCause().toString()));
            }
        }
        say(Proxy.isProxyClass(calls.getClass()) + " " + (Proxy.getInvocationHandler(calls) == handler) + (calls instanceof Base) + (calls instanceof Proxy) + Proxy.isProxyClass(String.class));
        say(Base.class.getMethod("hello", String.class).invoke(calls, "again"));
        Object other = Proxy.newProxyInstance(Mirrors.class.getClassLoader(), new Class<?>[] {Calls.class}, handler);
        say((other.getClass() == calls.getClass()) + " " + String.class.getMethod("length").invoke("four"));
        List<String> sorted = Arrays.asList("b", "c", "a");
        @SuppressWarnings("unchecked") Comparator<String> backwards = (Comparator<String>) Proxy.newProxyInstance(Mirrors.class.getClassLoader(), new Class<?>[] {Comparator.class}, (self, method, args) -> ((String) args[1]).compareTo((String) args[0]));
        Collections.sort(sorted, backwards);
        say(sorted);
        try {
            Proxy.newProxyInstance(Mirrors.class.getClassLoader(), new Class<?>[] {String.class}, handler);
        } catch (IllegalArgumentException e) {
            say(e.getMessage());
        }
    }

    public void run() {
        try {
            marks();
            classes();
            proxies();
        } catch (Exception e) {
            say(e);
        }
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Mirrors mirrors = new Mirrors();
        mirrors.run();
        System.out.print(mirrors);
    }
}
