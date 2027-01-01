// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto.spec;

public class GCMParameterSpec implements java.security.spec.AlgorithmParameterSpec {
    private final int bits;
    private final byte[] iv;
    public GCMParameterSpec(int bits, byte[] iv) { this.bits = bits; this.iv = iv.clone(); }
    public GCMParameterSpec(int bits, byte[] iv, int start, int count) { this(bits, java.util.Arrays.copyOfRange(iv, start, start + count)); }
    public int getTLen() { return bits; }
    public byte[] getIV() { return iv.clone(); }
}
