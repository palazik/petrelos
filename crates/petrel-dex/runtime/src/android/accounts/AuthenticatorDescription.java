// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

/** An app that knows how to sign in somewhere. */
public class AuthenticatorDescription {
    public final String type, packageName;
    public final int labelId, iconId, smallIconId, accountPreferencesId;
    public final boolean customTokens;
    public AuthenticatorDescription(String type, String name, int label, int icon, int small, int settings) { this(type, name, label, icon, small, settings, false); }
    public AuthenticatorDescription(String type, String name, int label, int icon, int small, int settings, boolean own) { if (type == null || name == null) throw new IllegalArgumentException(type == null ? "type cannot be null" : "packageName cannot be null"); this.type = type; packageName = name; labelId = label; iconId = icon; smallIconId = small; accountPreferencesId = settings; customTokens = own; }
    public boolean equals(Object other) { return other instanceof AuthenticatorDescription && ((AuthenticatorDescription) other).type.equals(type); }
    public int hashCode() { return type.hashCode(); }
    public String toString() { return "AuthenticatorDescription {type=" + type + "}"; }
}
