// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

public class SecureRandom extends java.util.Random {
    public SecureRandom() {}

    public SecureRandom(byte[] seed) {}

    public static SecureRandom getInstance(String name) { return new SecureRandom(); }
    public static SecureRandom getInstanceStrong() { return new SecureRandom(); }
    public void setSeed(byte[] seed) {}
    public byte[] generateSeed(int count) { return getSeed(count); }

    public static byte[] getSeed(int count) {
        byte[] out = new byte[count];
        new SecureRandom().nextBytes(out);
        return out;
    }
}
