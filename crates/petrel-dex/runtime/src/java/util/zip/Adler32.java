// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

public class Adler32 implements Checksum {
    private int a = 1, b;

    public void update(int value) {
        a = (a + (value & 255)) % 65521;
        b = (b + a) % 65521;
    }

    public void update(byte[] bytes) { update(bytes, 0, bytes.length); }
    public void update(byte[] bytes, int start, int count) { for (int i = 0; i < count; i++) update(bytes[start + i]); }
    public long getValue() { return (long) b << 16 | a; }

    public void reset() {
        a = 1;
        b = 0;
    }
}
