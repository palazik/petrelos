// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto;

import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.AlgorithmParameterSpec;
import java.util.Arrays;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import petrel.Secret;

/** AES, in the ways that apps use it: ECB, CBC, CTR and GCM. */
public class Cipher {
    public static final int ENCRYPT_MODE = 1, DECRYPT_MODE = 2, WRAP_MODE = 3, UNWRAP_MODE = 4, PUBLIC_KEY = 1, PRIVATE_KEY = 2, SECRET_KEY = 3;
    private static final int GCM = 3;
    private final String name;
    private final int mode;
    private final boolean pads;
    private int way, bits = 128, size;
    private byte[] key, start, now, more = new byte[0], data = new byte[64];

    private Cipher(String name, int mode, boolean pads) { this.name = name; this.mode = mode; this.pads = pads; }

    public static final Cipher getInstance(String name) throws NoSuchAlgorithmException, NoSuchPaddingException {
        String[] parts = name.toUpperCase().split("/");
        String mode = parts.length > 1 ? parts[1] : "ECB", padding = parts.length > 2 ? parts[2] : "PKCS5PADDING";
        int kind = mode.equals("ECB") ? Secret.ECB : mode.equals("CBC") ? Secret.CBC : mode.equals("CTR") ? Secret.CTR : mode.equals("GCM") ? GCM : -1;
        if (!parts[0].equals("AES") || kind < 0) throw new NoSuchAlgorithmException("No provider found for " + name);
        boolean pads = padding.equals("PKCS5PADDING") || padding.equals("PKCS7PADDING");
        if (!pads && !padding.equals("NOPADDING")) throw new NoSuchPaddingException(padding);
        return new Cipher(name, kind, pads && kind < Secret.CTR);
    }

    public static final Cipher getInstance(String name, String provider) throws NoSuchAlgorithmException, NoSuchPaddingException { return getInstance(name); }
    public static final int getMaxAllowedKeyLength(String name) { return Integer.MAX_VALUE; }
    public final String getAlgorithm() { return name; }
    public final int getBlockSize() { return 16; }
    public final byte[] getIV() { return start == null ? null : start.clone(); }

    public final int getOutputSize(int more) {
        int all = size + more;
        return mode == GCM ? way == ENCRYPT_MODE ? all + bits / 8 : Math.max(0, all - bits / 8) : pads && way == ENCRYPT_MODE ? (all / 16 + 1) * 16 : all;
    }

    public final void init(int way, Key key) throws InvalidKeyException {
        try {
            init(way, key, (AlgorithmParameterSpec) null);
        } catch (InvalidAlgorithmParameterException e) {
            throw new InvalidKeyException(e.getMessage());
        }
    }

    public final void init(int way, Key key, SecureRandom random) throws InvalidKeyException { init(way, key); }
    public final void init(int way, Key key, AlgorithmParameterSpec spec, SecureRandom random) throws InvalidKeyException, InvalidAlgorithmParameterException { init(way, key, spec); }

    public final void init(int way, Key key, AlgorithmParameterSpec spec) throws InvalidKeyException, InvalidAlgorithmParameterException {
        byte[] own = key == null ? null : key.getEncoded();
        if (own == null || own.length != 16 && own.length != 24 && own.length != 32) throw new InvalidKeyException("Unsupported key size: " + (own == null ? 0 : own.length) + " bytes");
        byte[] iv = spec instanceof GCMParameterSpec ? ((GCMParameterSpec) spec).getIV() : spec instanceof IvParameterSpec ? ((IvParameterSpec) spec).getIV() : null;
        if (spec != null && iv == null) throw new InvalidAlgorithmParameterException("Unknown parameters");
        boolean seals = way == ENCRYPT_MODE || way == WRAP_MODE;
        if (iv == null && mode != Secret.ECB) {
            if (!seals) throw new InvalidAlgorithmParameterException("An IV is needed");
            iv = SecureRandom.getSeed(mode == GCM ? 12 : 16);
        }
        if (iv != null && mode != GCM && iv.length != 16) throw new InvalidAlgorithmParameterException("expected IV length of 16 but was " + iv.length);
        if (spec instanceof GCMParameterSpec) bits = ((GCMParameterSpec) spec).getTLen();
        this.way = seals ? ENCRYPT_MODE : DECRYPT_MODE;
        this.key = own;
        start = mode == Secret.ECB ? null : iv;
        again();
    }

    private void again() {
        size = 0;
        more = new byte[0];
        now = start == null ? new byte[0] : start.clone();
    }

    private void ready() { if (key == null) throw new IllegalStateException("Cipher is not initialized"); }

    public final void updateAAD(byte[] bytes) { updateAAD(bytes, 0, bytes.length); }

    public final void updateAAD(byte[] bytes, int from, int count) {
        ready();
        int old = more.length;
        more = Arrays.copyOf(more, old + count);
        System.arraycopy(bytes, from, more, old, count);
    }

    public final byte[] update(byte[] bytes) { return update(bytes, 0, bytes.length); }

    public final byte[] update(byte[] bytes, int from, int count) {
        ready();
        if (size + count > data.length) data = Arrays.copyOf(data, Math.max(size + count, data.length * 2));
        System.arraycopy(bytes, from, data, size, count);
        size += count;
        if (mode == GCM) return null;
        // The last block waits, if it may be the one with the padding.
        int whole = pads && way == DECRYPT_MODE ? Math.max(0, size - 1) / 16 * 16 : size / 16 * 16;
        return whole == 0 ? null : take(whole);
    }

    public final int update(byte[] bytes, int from, int count, byte[] out, int at) throws ShortBufferException { return put(update(bytes, from, count), out, at); }
    public final int update(byte[] bytes, int from, int count, byte[] out) throws ShortBufferException { return update(bytes, from, count, out, 0); }

    private static int put(byte[] made, byte[] out, int at) throws ShortBufferException {
        if (made == null) return 0;
        if (out.length - at < made.length) throw new ShortBufferException("output buffer too small");
        System.arraycopy(made, 0, out, at, made.length);
        return made.length;
    }

    private byte[] take(int count) {
        Secret.chain(mode, way == DECRYPT_MODE, key, now, data, 0, count);
        byte[] out = Arrays.copyOf(data, count);
        size -= count;
        System.arraycopy(data, count, data, 0, size);
        return out;
    }

    public final byte[] doFinal() throws IllegalBlockSizeException, BadPaddingException {
        ready();
        byte[] out;
        if (mode == GCM) {
            out = Secret.seal(way == DECRYPT_MODE, key, start, more, Arrays.copyOf(data, size), bits);
            if (out == null) {
                again();
                throw new AEADBadTagException("mac check in GCM failed");
            }
        } else {
            if (pads && way == ENCRYPT_MODE) {
                int missing = 16 - size % 16;
                if (size + missing > data.length) data = Arrays.copyOf(data, size + missing);
                Arrays.fill(data, size, size + missing, (byte) missing);
                size += missing;
            }
            if (mode != Secret.CTR && size % 16 != 0) throw new IllegalBlockSizeException("data not block size aligned");
            out = take(size);
            if (pads && way == DECRYPT_MODE) {
                if (out.length == 0) return out;
                int extra = out[out.length - 1];
                boolean fits = extra > 0 && extra <= 16;
                for (int i = 1; fits && i <= extra; i++) fits = out[out.length - i] == extra;
                if (!fits) {
                    again();
                    throw new BadPaddingException("pad block corrupted");
                }
                out = Arrays.copyOf(out, out.length - extra);
            }
        }
        again();
        return out;
    }

    /** What is still there comes out together with what is added. */
    public final byte[] doFinal(byte[] bytes, int from, int count) throws IllegalBlockSizeException, BadPaddingException {
        byte[] first = update(bytes, from, count), rest = doFinal();
        if (first == null || first.length == 0) return rest;
        byte[] out = Arrays.copyOf(first, first.length + rest.length);
        System.arraycopy(rest, 0, out, first.length, rest.length);
        return out;
    }

    public final byte[] doFinal(byte[] bytes) throws IllegalBlockSizeException, BadPaddingException { return doFinal(bytes, 0, bytes.length); }
    public final int doFinal(byte[] out, int at) throws IllegalBlockSizeException, ShortBufferException, BadPaddingException { return put(doFinal(), out, at); }
    public final int doFinal(byte[] bytes, int from, int count, byte[] out) throws ShortBufferException, IllegalBlockSizeException, BadPaddingException { return put(doFinal(bytes, from, count), out, 0); }
    public final int doFinal(byte[] bytes, int from, int count, byte[] out, int at) throws ShortBufferException, IllegalBlockSizeException, BadPaddingException { return put(doFinal(bytes, from, count), out, at); }
}
