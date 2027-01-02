// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

import java.util.Collections;
import java.util.Enumeration;

public abstract class PermissionCollection implements java.io.Serializable {
    private volatile boolean fixed;
    public PermissionCollection() {}
    public abstract void add(Permission one);
    public abstract boolean implies(Permission one);
    public abstract Enumeration<Permission> elements();
    public java.util.stream.Stream<Permission> elementsAsStream() { return Collections.list(elements()).stream(); }
    public void setReadOnly() { fixed = true; }
    public boolean isReadOnly() { return fixed; }

    public String toString() {
        StringBuilder out = new StringBuilder(getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(this)) + " (\n");
        for (Permission one : Collections.list(elements())) out.append(' ').append(one).append('\n');
        return out.append(")\n").toString();
    }
}
