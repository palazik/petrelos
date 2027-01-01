// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

public class CRC32 implements Checksum {
    private static final int[] TABLE = new int[256];

    static {
        for (int i = 0; i < 256; i++) {
            int value = i;
            for (int k = 0; k < 8; k++) value = (value & 1) != 0 ? value >>> 1 ^ 0xedb88320 : value >>> 1;
            TABLE[i] = value;
        }
    }

    private int value = -1;

    public void update(int b) { value = TABLE[(value ^ b) & 255] ^ value >>> 8; }
    public void update(byte[] bytes) { update(bytes, 0, bytes.length); }
    public void update(byte[] bytes, int start, int count) { for (int i = 0; i < count; i++) update(bytes[start + i]); }
    public long getValue() { return ~value & 0xffffffffL; }
    public void reset() { value = -1; }
}
