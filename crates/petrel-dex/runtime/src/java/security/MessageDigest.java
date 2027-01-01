// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** MD5, SHA-1 and SHA-256, from their public descriptions. */
public class MessageDigest {
    private final String name;
    private final ByteArrayOutputStream data = new ByteArrayOutputStream();

    private MessageDigest(String name) {
        this.name = name;
    }

    public static MessageDigest getInstance(String name) throws NoSuchAlgorithmException {
        String plain = name.toUpperCase().replace("SHA1", "SHA-1").replace("SHA256", "SHA-256");
        if (plain.equals("SHA")) plain = "SHA-1";
        if (!Arrays.asList("MD5", "SHA-1", "SHA-256").contains(plain)) {
            throw new NoSuchAlgorithmException(name + " MessageDigest not available");
        }
        return new MessageDigest(plain);
    }

    public final String getAlgorithm() { return name; }
    public final int getDigestLength() { return name.equals("MD5") ? 16 : name.equals("SHA-1") ? 20 : 32; }
    public void update(byte value) { data.write(value); }
    public void update(byte[] bytes) { data.write(bytes, 0, bytes.length); }
    public void update(byte[] bytes, int start, int count) { data.write(bytes, start, count); }
    public void reset() { data.reset(); }

    public byte[] digest(byte[] bytes) {
        update(bytes);
        return digest();
    }

    public static boolean isEqual(byte[] a, byte[] b) { return Arrays.equals(a, b); }

    public byte[] digest() {
        boolean small = name.equals("MD5");
        int size = data.size();
        byte[] all = Arrays.copyOf(data.toByteArray(), (size + 72) / 64 * 64);
        all[size] = (byte) 0x80;
        long bits = size * 8L;
        for (int i = 0; i < 8; i++) all[all.length - 1 - i] = (byte) (bits >> (small ? 56 - i * 8 : i * 8));
        reset();
        int[] state = name.equals("SHA-256") ? firstBits(8, 2) : new int[] {0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476, 0xc3d2e1f0};
        int[] words = new int[80];
        for (int at = 0; at < all.length; at += 64) {
            for (int i = 0; i < 16; i++) {
                int k = at + i * 4;
                words[i] = small
                    ? all[k] & 255 | (all[k + 1] & 255) << 8 | (all[k + 2] & 255) << 16 | all[k + 3] << 24
                    : all[k] << 24 | (all[k + 1] & 255) << 16 | (all[k + 2] & 255) << 8 | all[k + 3] & 255;
            }
            if (small) md5(state, words);
            else if (state.length == 5) sha1(state, words);
            else sha256(state, words);
        }
        byte[] out = new byte[getDigestLength()];
        for (int i = 0; i < out.length; i++) out[i] = (byte) (state[i / 4] >> (small ? i % 4 * 8 : 24 - i % 4 * 8));
        return out;
    }

    private static int turn(int value, int by) { return value << by | value >>> 32 - by; }

    private static void md5(int[] state, int[] words) {
        int[] turns = {7, 12, 17, 22, 5, 9, 14, 20, 4, 11, 16, 23, 6, 10, 15, 21};
        int a = state[0], b = state[1], c = state[2], d = state[3];
        for (int i = 0; i < 64; i++) {
            int round = i / 16;
            int mix = round == 0 ? b & c | ~b & d : round == 1 ? d & b | ~d & c : round == 2 ? b ^ c ^ d : c ^ (b | ~d);
            int word = round == 0 ? i : round == 1 ? 5 * i + 1 : round == 2 ? 3 * i + 5 : 7 * i;
            int key = (int) (long) (Math.abs(Math.sin(i + 1)) * 4294967296.0);
            int next = b + turn(a + mix + key + words[word & 15], turns[round * 4 + i % 4]);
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

    private static void sha1(int[] state, int[] words) {
        int[] keys = {0x5a827999, 0x6ed9eba1, 0x8f1bbcdc, 0xca62c1d6};
        for (int i = 16; i < 80; i++) words[i] = turn(words[i - 3] ^ words[i - 8] ^ words[i - 14] ^ words[i - 16], 1);
        int a = state[0], b = state[1], c = state[2], d = state[3], e = state[4];
        for (int i = 0; i < 80; i++) {
            int round = i / 20;
            int mix = round == 0 ? b & c | ~b & d : round == 2 ? b & c | b & d | c & d : b ^ c ^ d;
            int next = turn(a, 5) + mix + e + keys[round] + words[i];
            e = d;
            d = c;
            c = turn(b, 30);
            b = a;
            a = next;
        }
        state[0] += a;
        state[1] += b;
        state[2] += c;
        state[3] += d;
        state[4] += e;
    }

    private static int[] keys;

    /** The first bits behind the point of the roots of the first primes. */
    private static int[] firstBits(int count, int root) {
        int[] out = new int[count];
        int found = 0;
        for (int n = 2; found < count; n++) {
            boolean prime = true;
            for (int k = 2; k * k <= n; k++) if (n % k == 0) prime = false;
            if (!prime) continue;
            double value = root == 2 ? Math.sqrt(n) : Math.cbrt(n);
            out[found++] = (int) (long) ((value - Math.floor(value)) * 4294967296.0);
        }
        return out;
    }

    private static void sha256(int[] state, int[] words) {
        if (keys == null) keys = firstBits(64, 3);
        for (int i = 16; i < 64; i++) {
            int x = words[i - 15], y = words[i - 2];
            words[i] = words[i - 16] + words[i - 7] + (turn(x, 25) ^ turn(x, 14) ^ x >>> 3) + (turn(y, 15) ^ turn(y, 13) ^ y >>> 10);
        }
        int[] s = state.clone();
        for (int i = 0; i < 64; i++) {
            int a = s[0], e = s[4];
            int one = s[7] + (turn(e, 26) ^ turn(e, 21) ^ turn(e, 7)) + (e & s[5] ^ ~e & s[6]) + keys[i] + words[i];
            int two = (turn(a, 30) ^ turn(a, 19) ^ turn(a, 10)) + (a & s[1] ^ a & s[2] ^ s[1] & s[2]);
            System.arraycopy(s, 0, s, 1, 7);
            s[4] += one;
            s[0] = one + two;
        }
        for (int i = 0; i < 8; i++) state[i] += s[i];
    }
}
