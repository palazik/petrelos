// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/** Looks for methods by what they are called, as animations and layouts do. */
public final class Access {
    private Access() {}

    private static String upper(String name) { return Character.toUpperCase(name.charAt(0)) + name.substring(1); }

    /** The setter of a property, for a value that is given as one of these. */
    public static Method setter(Class<?> owner, String name, Class<?>... kinds) {
        String wanted = "set" + upper(name);
        for (Class<?> kind : kinds) {
            try {
                return owner.getMethod(wanted, kind);
            } catch (NoSuchMethodException e) {
                // Perhaps with the next kind.
            }
        }
        return null;
    }

    public static Method getter(Class<?> owner, String name) {
        for (String wanted : new String[] {"get" + upper(name), "is" + upper(name), name}) {
            try {
                return owner.getMethod(wanted);
            } catch (NoSuchMethodException e) {
                // Perhaps under the next name.
            }
        }
        return null;
    }

    /** Calls a method. What it throws goes on as if it had been called directly. */
    public static Object call(Method method, Object target, Object... values) {
        if (method == null) return null;
        try {
            return method.invoke(target, values);
        } catch (InvocationTargetException e) {
            throw Access.<RuntimeException>passed(e.getCause());
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private static <E extends Throwable> E passed(Throwable error) throws E { throw (E) error; }
}
