// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Hashes, ciphers and chance. The Rust side of it is `src/vm/native/secret.rs`. */
public final class Secret {
    private Secret() {}

    public static final int ECB = 0, CBC = 1, CTR = 2;

    /** The kinds of hashes are 1, 224, 256, 384 and 512. */
    public static native byte[] hash(int kind, byte[] data, int size);
    public static native byte[] mac(int kind, byte[] key, byte[] data, int size);
    /** PBKDF2. */
    public static native byte[] stretch(int kind, byte[] password, byte[] salt, int rounds, int length);
    /** Turns whole blocks with AES where they are. `start` changes to what the next ones need. */
    public static native void chain(int mode, boolean open, byte[] key, byte[] start, byte[] data, int from, int count);
    /** AES-GCM for all of it. Null if the seal at the end is broken. */
    public static native byte[] seal(boolean open, byte[] key, byte[] start, byte[] more, byte[] data, int bits);
    /** Fills it with numbers that nobody can know before. */
    public static native void random(byte[] out);

    /** The number of a hash by its name, or 0. */
    public static int kind(String name) {
        String plain = name.toUpperCase().replace("-", "").replace("_", "");
        return plain.equals("SHA") || plain.equals("SHA1") ? 1 : plain.equals("SHA224") ? 224 : plain.equals("SHA256") ? 256 : plain.equals("SHA384") ? 384 : plain.equals("SHA512") ? 512 : 0;
    }
}
