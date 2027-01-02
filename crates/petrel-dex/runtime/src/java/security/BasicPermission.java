// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

/** Leave with a name that may end in a star. */
public abstract class BasicPermission extends Permission {
    public BasicPermission(String name) {
        super(name);
        if (name == null) throw new NullPointerException("name can't be null");
        if (name.isEmpty()) throw new IllegalArgumentException("name can't be empty");
    }

    public BasicPermission(String name, String actions) { this(name); }
    public String getActions() { return ""; }

    public boolean implies(Permission other) {
        if (other == null || other.getClass() != getClass()) return false;
        String own = getName(), name = other.getName();
        return own.equals("*") || own.equals(name) || own.endsWith(".*") && name.length() >= own.length() && name.startsWith(own.substring(0, own.length() - 1));
    }

    public boolean equals(Object other) { return this == other || other != null && other.getClass() == getClass() && getName().equals(((BasicPermission) other).getName()); }
    public int hashCode() { return getName().hashCode(); }
}
