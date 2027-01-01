// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

public interface InvocationHandler { Object invoke(Object proxy, Method method, Object[] args) throws Throwable; }
