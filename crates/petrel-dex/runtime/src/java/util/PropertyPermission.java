// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** Leave to read or write a property. Nobody asks for it, as there is no guard. */
public final class PropertyPermission extends java.security.BasicPermission {
    private final String actions;

    public PropertyPermission(String name, String actions) {
        super(name, actions);
        boolean read = false, write = false;
        for (String one : Objects.requireNonNull(actions).toLowerCase(Locale.ENGLISH).split(",")) {
            if (one.trim().equals("read")) read = true;
            else if (one.trim().equals("write")) write = true;
            else throw new IllegalArgumentException("invalid permission: " + actions);
        }
        this.actions = read && write ? "read,write" : read ? "read" : "write";
    }

    public String getActions() { return actions; }
    public boolean implies(java.security.Permission other) { return super.implies(other) && Arrays.asList(actions.split(",")).containsAll(Arrays.asList(other.getActions().split(","))); }
    public boolean equals(Object other) { return super.equals(other) && actions.equals(((PropertyPermission) other).actions); }
}
