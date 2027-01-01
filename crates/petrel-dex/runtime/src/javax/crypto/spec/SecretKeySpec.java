// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto.spec;

public class SecretKeySpec implements javax.crypto.SecretKey, java.security.spec.KeySpec {
    private final byte[] key;
    private final String name;

    public SecretKeySpec(byte[] key, String name) {
        if (key == null || name == null || key.length == 0) throw new IllegalArgumentException("Empty key");
        this.key = key.clone();
        this.name = name;
    }

    public SecretKeySpec(byte[] key, int start, int count, String name) { this(java.util.Arrays.copyOfRange(key, start, start + count), name); }
    public String getAlgorithm() { return name; }
    public String getFormat() { return "RAW"; }
    public byte[] getEncoded() { return key.clone(); }
    public boolean equals(Object o) { return o instanceof SecretKeySpec && java.util.Arrays.equals(key, ((SecretKeySpec) o).key) && name.equalsIgnoreCase(((SecretKeySpec) o).name); }
    public int hashCode() { return java.util.Arrays.hashCode(key); }
}
