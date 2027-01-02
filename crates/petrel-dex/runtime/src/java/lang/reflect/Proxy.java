// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import petrel.Members;

public class Proxy implements java.io.Serializable {
    private static final HashMap<List<Class<?>>, Class<?>> MADE = new HashMap<>();
    protected InvocationHandler h;

    protected Proxy(InvocationHandler h) { this.h = java.util.Objects.requireNonNull(h); }

    public static synchronized Class<?> getProxyClass(ClassLoader loader, Class<?>... types) {
        List<Class<?>> key = Arrays.asList(types.clone());
        Class<?> made = MADE.get(key);
        if (made != null) return made;
        for (int i = 0; i < types.length; i++) {
            if (!types[i].isInterface()) throw new IllegalArgumentException(types[i].getName() + " is not an interface");
            if (key.indexOf(types[i]) != i) throw new IllegalArgumentException("repeated interface: " + types[i].getName());
        }
        made = Members.proxyClass("L$Proxy" + MADE.size() + ";", types);
        MADE.put(key, made);
        return made;
    }

    public static Object newProxyInstance(ClassLoader loader, Class<?>[] types, InvocationHandler handler) {
        java.util.Objects.requireNonNull(handler);
        try {
            Proxy made = (Proxy) Members.allocate(getProxyClass(loader, types));
            made.h = handler;
            return made;
        } catch (InstantiationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean isProxyClass(Class<?> type) { return type.getSuperclass() == Proxy.class; }

    public static InvocationHandler getInvocationHandler(Object proxy) {
        if (!(proxy instanceof Proxy)) throw new IllegalArgumentException("not a proxy instance");
        return ((Proxy) proxy).h;
    }

    public static InvocationHandler petrelHandler(Object proxy) { return ((Proxy) proxy).h; }
}
