// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public final class LinkPermission extends java.security.BasicPermission {
    private static String known(String name) { if (!name.equals("hard") && !name.equals("symbolic")) throw new IllegalArgumentException("name: " + name); return name; }
    public LinkPermission(String name) { super(known(name)); }

    public LinkPermission(String name, String actions) {
        this(name);
        if (actions != null && !actions.isEmpty()) throw new IllegalArgumentException("actions: " + actions);
    }
}
