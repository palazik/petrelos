// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import javax.crypto.spec.SecretKeySpec;

public class KeyGenerator {
    private final String name;
    private int bits;
    private KeyGenerator(String name, int bits) { this.name = name; this.bits = bits; }

    public static KeyGenerator getInstance(String name) throws NoSuchAlgorithmException {
        if (name.equalsIgnoreCase("AES")) return new KeyGenerator("AES", 256);
        if (name.toUpperCase().startsWith("HMAC") && petrel.Secret.kind(name.substring(4)) != 0) return new KeyGenerator(name, 256);
        throw new NoSuchAlgorithmException(name + " KeyGenerator not available");
    }

    public static KeyGenerator getInstance(String name, String provider) throws NoSuchAlgorithmException {
        if (provider.equals("AndroidKeyStore")) throw new NoSuchAlgorithmException("There is no key store here");
        return getInstance(name);
    }

    public final String getAlgorithm() { return name; }
    public final void init(int bits) { this.bits = bits; }
    public final void init(int bits, SecureRandom random) { this.bits = bits; }
    public final void init(SecureRandom random) {}
    public final SecretKey generateKey() { return new SecretKeySpec(SecureRandom.getSeed(bits / 8), name); }
}
