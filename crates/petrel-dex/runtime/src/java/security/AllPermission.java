// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

public final class AllPermission extends Permission {
    public AllPermission() { super("<all permissions>"); }
    public AllPermission(String name, String actions) { this(); }
    public String getActions() { return "<all actions>"; }
    public boolean implies(Permission other) { return true; }
    public boolean equals(Object other) { return other instanceof AllPermission; }
    public int hashCode() { return 1; }
}
