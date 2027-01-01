// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Boolean implements java.io.Serializable, Comparable<Boolean> {
    public static final Class<Boolean> TYPE = (Class<Boolean>) Class.primitive("Z");
    public static final Boolean TRUE = new Boolean(true);
    public static final Boolean FALSE = new Boolean(false);

    private final boolean value;

    public Boolean(boolean value) {
        this.value = value;
    }

    public Boolean(String text) {
        this(parseBoolean(text));
    }

    public static Boolean valueOf(boolean value) { return value ? TRUE : FALSE; }
    public static Boolean valueOf(String text) { return valueOf(parseBoolean(text)); }
    public static boolean parseBoolean(String text) { return "true".equalsIgnoreCase(text); }
    public static boolean getBoolean(String name) { return false; }
    public boolean booleanValue() { return value; }
    public static String toString(boolean value) { return value ? "true" : "false"; }
    public String toString() { return toString(value); }
    public int hashCode() { return hashCode(value); }
    public static int hashCode(boolean value) { return value ? 1231 : 1237; }
    public int compareTo(Boolean other) { return compare(value, other.value); }
    public static int compare(boolean a, boolean b) { return a == b ? 0 : a ? 1 : -1; }
    public static boolean logicalAnd(boolean a, boolean b) { return a & b; }
    public static boolean logicalOr(boolean a, boolean b) { return a | b; }
    public static boolean logicalXor(boolean a, boolean b) { return a ^ b; }

    public boolean equals(Object other) {
        return other instanceof Boolean && ((Boolean) other).value == value;
    }
}
