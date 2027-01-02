// SPDX-License-Identifier: GPL-3.0-or-later
package javax.security.auth.x500;

/** A name in a certificate. */
public final class X500Principal implements java.security.Principal, java.io.Serializable {
    public static final String RFC1779 = "RFC1779", RFC2253 = "RFC2253", CANONICAL = "CANONICAL";
    private final byte[] bytes;
    private final String name;

    public X500Principal(byte[] bytes) {
        this.bytes = bytes.clone();
        name = petrel.Names.read(bytes);
    }

    /** The bytes of a name that was typed are not known. */
    public X500Principal(String name) {
        if (name == null) throw new NullPointerException("provided null name");
        this.name = name;
        bytes = null;
    }

    public String getName() { return name; }
    public String getName(String format) {
        switch (format.toUpperCase(java.util.Locale.ROOT)) {
            case RFC2253: case RFC1779: return name;
            case CANONICAL: return name.toLowerCase(java.util.Locale.ROOT);
            default: throw new IllegalArgumentException("invalid format specified");
        }
    }
    public byte[] getEncoded() {
        if (bytes == null) throw new UnsupportedOperationException("a typed name has no encoded form");
        return bytes.clone();
    }
    public int hashCode() { return getName(CANONICAL).hashCode(); }
    public boolean equals(Object other) { return other instanceof X500Principal && ((X500Principal) other).getName(CANONICAL).equals(getName(CANONICAL)); }
    public String toString() { return name.replace(",", ", "); }
}
