// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto.spec;

public class IvParameterSpec implements java.security.spec.AlgorithmParameterSpec {
    private final byte[] iv;
    public IvParameterSpec(byte[] iv) { this.iv = iv.clone(); }
    public IvParameterSpec(byte[] iv, int start, int count) { this.iv = java.util.Arrays.copyOfRange(iv, start, start + count); }
    public byte[] getIV() { return iv.clone(); }
}
