// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

import java.util.Arrays;
import petrel.Secret;

/** MD5 is from its public description, and the others are from Rust. */
public class MessageDigest {
    private final String name;
    private byte[] data = new byte[64];
    private int size;

    private MessageDigest(String name) { this.name = name; }

    public static MessageDigest getInstance(String name) throws NoSuchAlgorithmException {
        int kind = Secret.kind(name);
        if (kind == 0 && !name.equalsIgnoreCase("MD5")) throw new NoSuchAlgorithmException(name + " MessageDigest not available");
        return new MessageDigest(kind == 0 ? "MD5" : "SHA-" + kind);
    }

    public static MessageDigest getInstance(String name, String provider) throws NoSuchAlgorithmException { return getInstance(name); }
    public final String getAlgorithm() { return name; }
    public final int getDigestLength() { int kind = Secret.kind(name); return kind == 0 ? 16 : kind == 1 ? 20 : kind / 8; }

    private void room(int more) { if (size + more > data.length) data = Arrays.copyOf(data, Math.max(size + more, data.length * 2)); }

    public void update(byte value) {
        room(1);
        data[size++] = value;
    }

    public void update(byte[] bytes) { update(bytes, 0, bytes.length); }

    public void update(byte[] bytes, int start, int count) {
        room(count);
        System.arraycopy(bytes, start, data, size, count);
        size += count;
    }

    public void update(java.nio.ByteBuffer from) {
        byte[] all = new byte[from.remaining()];
        from.get(all);
        update(all);
    }

    public void reset() { size = 0; }

    public byte[] digest(byte[] bytes) {
        update(bytes);
        return digest();
    }

    public static boolean isEqual(byte[] a, byte[] b) {
        if (a == null || b == null || a.length != b.length) return a == b;
        int all = 0;
        for (int i = 0; i < a.length; i++) all |= a[i] ^ b[i];
        return all == 0;
    }

    public byte[] digest() {
        int kind = Secret.kind(name);
        byte[] out = kind == 0 ? md5() : Secret.hash(kind, data, size);
        reset();
        return out;
    }

    private static int turn(int value, int by) { return value << by | value >>> 32 - by; }
    private static final int[] TURNS = {7, 12, 17, 22, 5, 9, 14, 20, 4, 11, 16, 23, 6, 10, 15, 21};
    private static int[] keys;

    private byte[] md5() {
        if (keys == null) {
            int[] all = new int[64];
            for (int i = 0; i < 64; i++) all[i] = (int) (long) (Math.abs(Math.sin(i + 1)) * 4294967296.0);
            keys = all;
        }
        byte[] all = Arrays.copyOf(Arrays.copyOf(data, size), (size + 72) / 64 * 64);
        all[size] = (byte) 0x80;
        long bits = size * 8L;
        for (int i = 0; i < 8; i++) all[all.length - 8 + i] = (byte) (bits >> i * 8);
        int[] state = {0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476}, words = new int[16];
        for (int at = 0; at < all.length; at += 64) {
            for (int i = 0; i < 16; i++) {
                int k = at + i * 4;
                words[i] = all[k] & 255 | (all[k + 1] & 255) << 8 | (all[k + 2] & 255) << 16 | all[k + 3] << 24;
            }
            int a = state[0], b = state[1], c = state[2], d = state[3];
            for (int i = 0; i < 64; i++) {
                int round = i / 16;
                int mix = round == 0 ? b & c | ~b & d : round == 1 ? d & b | ~d & c : round == 2 ? b ^ c ^ d : c ^ (b | ~d);
                int word = round == 0 ? i : round == 1 ? 5 * i + 1 : round == 2 ? 3 * i + 5 : 7 * i;
                int next = b + turn(a + mix + keys[i] + words[word & 15], TURNS[round * 4 + i % 4]);
                a = d;
                d = c;
                c = b;
                b = next;
            }
            state[0] += a;
            state[1] += b;
            state[2] += c;
            state[3] += d;
        }
        byte[] out = new byte[16];
        for (int i = 0; i < 16; i++) out[i] = (byte) (state[i / 4] >> i % 4 * 8);
        return out;
    }
}
