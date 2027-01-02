// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

public abstract class Permission implements java.io.Serializable {
    private final String name;
    public Permission(String name) { this.name = name; }
    public final String getName() { return name; }
    public abstract String getActions();
    public abstract boolean implies(Permission other);
}
