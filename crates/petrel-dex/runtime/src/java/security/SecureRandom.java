// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

/** Its numbers come from the kernel, whatever seed it gets. */
public class SecureRandom extends java.util.Random {
    public SecureRandom() {}
    public SecureRandom(byte[] seed) {}
    public static SecureRandom getInstance(String name) { return new SecureRandom(); }
    public static SecureRandom getInstance(String name, String provider) { return new SecureRandom(); }
    public static SecureRandom getInstanceStrong() { return new SecureRandom(); }
    public String getAlgorithm() { return "SHA1PRNG"; }
    public void setSeed(byte[] seed) {}
    public void setSeed(long seed) {}
    public void nextBytes(byte[] out) { petrel.Secret.random(out); }

    protected int next(int bits) {
        byte[] four = new byte[4];
        petrel.Secret.random(four);
        int all = four[0] << 24 | (four[1] & 255) << 16 | (four[2] & 255) << 8 | four[3] & 255;
        return all >>> 32 - bits;
    }

    public byte[] generateSeed(int count) { return getSeed(count); }

    public static byte[] getSeed(int count) {
        byte[] out = new byte[count];
        petrel.Secret.random(out);
        return out;
    }
}
