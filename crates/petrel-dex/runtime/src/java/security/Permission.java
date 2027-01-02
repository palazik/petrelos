// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

/** Leave to do something. */
public abstract class Permission implements Guard, java.io.Serializable {
    private final String name;
    public Permission(String name) { this.name = name; }
    public final String getName() { return name; }
    public abstract String getActions();
    public abstract boolean implies(Permission other);
    public abstract boolean equals(Object other);
    public abstract int hashCode();
    public PermissionCollection newPermissionCollection() { return null; }

    /** There is nobody who could say no. */
    public void checkGuard(Object what) throws SecurityException {}

    public String toString() {
        String actions = getActions();
        return "(\"" + getClass().getName() + "\" \"" + name + "\"" + (actions == null || actions.isEmpty() ? "" : " \"" + actions + "\"") + ")";
    }
}
