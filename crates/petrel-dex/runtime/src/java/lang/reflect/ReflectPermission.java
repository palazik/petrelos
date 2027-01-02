// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

public final class ReflectPermission extends java.security.BasicPermission {
    public ReflectPermission(String name) { super(name); }

    public ReflectPermission(String name, String actions) {
        super(name, actions);
        if (actions != null && !actions.isEmpty()) throw new IllegalArgumentException("actions");
    }
}
