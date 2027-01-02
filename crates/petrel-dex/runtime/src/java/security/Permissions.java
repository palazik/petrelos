// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;

/** Leave of any kinds. */
public final class Permissions extends PermissionCollection {
    private final LinkedHashSet<Permission> all = new LinkedHashSet<>();
    public Permissions() {}

    public synchronized void add(Permission one) {
        if (isReadOnly()) throw new SecurityException("attempt to add a Permission to a readonly Permissions object");
        all.add(java.util.Objects.requireNonNull(one));
    }

    public synchronized boolean implies(Permission one) {
        for (Permission own : all) if (own.implies(one)) return true;
        return false;
    }

    public synchronized Enumeration<Permission> elements() { return Collections.enumeration(new java.util.ArrayList<>(all)); }
}
