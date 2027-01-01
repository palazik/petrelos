// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

public class Proxy {
    public static Object newProxyInstance(ClassLoader loader, Class<?>[] types, InvocationHandler handler) {
        throw new UnsupportedOperationException("java/lang/reflect/Proxy is not supported");
    }

    public static boolean isProxyClass(Class<?> type) {
        return false;
    }

    public static InvocationHandler getInvocationHandler(Object proxy) {
        throw new IllegalArgumentException("not a proxy instance");
    }
}
