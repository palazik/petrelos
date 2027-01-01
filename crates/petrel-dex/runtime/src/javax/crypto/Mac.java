// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto;

import java.security.InvalidKeyException;
import java.security.Key;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

public class Mac {
    private final String name;
    private final int kind;
    private byte[] key, data = new byte[64];
    private int size;
    private Mac(String name, int kind) { this.name = name; this.kind = kind; }

    public static Mac getInstance(String name) throws NoSuchAlgorithmException {
        int kind = name.toUpperCase().startsWith("HMAC") ? petrel.Secret.kind(name.substring(4)) : 0;
        if (kind == 0) throw new NoSuchAlgorithmException("Algorithm " + name + " not available");
        return new Mac(name, kind);
    }

    public static Mac getInstance(String name, String provider) throws NoSuchAlgorithmException { return getInstance(name); }
    public final String getAlgorithm() { return name; }
    public final int getMacLength() { return kind == 1 ? 20 : kind / 8; }

    public final void init(Key key) throws InvalidKeyException {
        if (key == null || key.getEncoded() == null) throw new InvalidKeyException("The key cannot be read");
        this.key = key.getEncoded();
        size = 0;
    }

    public final void update(byte one) { update(new byte[] {one}, 0, 1); }
    public final void update(byte[] bytes) { if (bytes != null) update(bytes, 0, bytes.length); }

    public final void update(byte[] bytes, int start, int count) {
        if (key == null) throw new IllegalStateException("MAC not initialized");
        if (size + count > data.length) data = Arrays.copyOf(data, Math.max(size + count, data.length * 2));
        System.arraycopy(bytes, start, data, size, count);
        size += count;
    }

    public final byte[] doFinal() {
        if (key == null) throw new IllegalStateException("MAC not initialized");
        byte[] out = petrel.Secret.mac(kind, key, data, size);
        size = 0;
        return out;
    }

    public final byte[] doFinal(byte[] bytes) { update(bytes); return doFinal(); }

    public final void doFinal(byte[] out, int at) throws ShortBufferException {
        byte[] made = doFinal();
        if (out.length - at < made.length) throw new ShortBufferException("Cannot store MAC in output buffer");
        System.arraycopy(made, 0, out, at, made.length);
    }

    public final void reset() { size = 0; }
}
