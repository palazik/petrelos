// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.util.Arrays;

/** Unpacks data. All of it is unpacked at once when the last piece is there, or as far as it goes. */
public class Inflater {
    private static final int MOST = 32 << 20;

    private final boolean bare;
    private byte[] in = new byte[0];
    private int given, used;
    private byte[] out = new byte[0];
    private int size, taken, bits, place;
    private boolean done;

    public Inflater() {
        this(false);
    }

    public Inflater(boolean bare) {
        this.bare = bare;
    }

    public void setInput(byte[] bytes) { setInput(bytes, 0, bytes.length); }

    public void setInput(byte[] bytes, int start, int count) {
        if (done) return;
        in = Arrays.copyOf(in, in.length + count);
        System.arraycopy(bytes, start, in, in.length - count, count);
        given = in.length;
    }

    public boolean finished() { return done && taken == size; }
    public boolean needsInput() { return !done; }
    public boolean needsDictionary() { return false; }
    public int getRemaining() { return done ? given - used : 0; }
    public long getBytesWritten() { return taken; }
    public int getTotalOut() { return taken; }
    public int getTotalIn() { return used; }
    public long getBytesRead() { return used; }
    public void end() {}

    public void reset() {
        in = new byte[0];
        out = new byte[0];
        given = used = size = taken = 0;
        done = false;
    }

    public int inflate(byte[] bytes) throws DataFormatException { return inflate(bytes, 0, bytes.length); }

    public int inflate(byte[] bytes, int start, int count) throws DataFormatException {
        if (!done && given > 0) unpack();
        int n = Math.min(count, size - taken);
        System.arraycopy(out, taken, bytes, start, n);
        taken += n;
        return n;
    }

    /** Thrown when the data stops in the middle. More may come. */
    private static final class Short extends RuntimeException {}

    private void unpack() throws DataFormatException {
        size = 0;
        place = bare ? 0 : 16;
        try {
            if (!bare && ((in[0] & 15) != 8 || ((in[0] & 255) << 8 | in[1] & 255) % 31 != 0)) throw new DataFormatException("incorrect header check");
            boolean last;
            do {
                last = read(1) == 1;
                int kind = read(2);
                if (kind == 0) stored();
                else if (kind == 1) fixed();
                else if (kind == 2) own();
                else throw new DataFormatException("invalid block type");
            } while (!last);
            used = Math.min(given, (place + 7) / 8 + (bare ? 0 : 4));
            done = true;
        } catch (Short | ArrayIndexOutOfBoundsException e) {
            size = Math.max(0, Math.min(size, taken));
        }
    }

    private int read(int count) {
        int value = 0;
        for (int i = 0; i < count; i++, place++) {
            if (place >> 3 >= given) throw new Short();
            value |= (in[place >> 3] >> (place & 7) & 1) << i;
        }
        return value;
    }

    private void put(int value) throws DataFormatException {
        if (size == out.length) {
            if (size >= MOST) throw new DataFormatException("the data is too large");
            out = Arrays.copyOf(out, Math.max(4096, size * 2));
        }
        out[size++] = (byte) value;
    }

    private void stored() throws DataFormatException {
        place = place + 7 & ~7;
        int count = read(16);
        read(16);
        for (int i = 0; i < count; i++) put(read(8));
    }

    /** How many codes have each length, and the signs in the order of their codes. */
    private static int[][] codes(int[] lengths, int from, int count) {
        int[] many = new int[16], starts = new int[16], signs = new int[count];
        for (int i = 0; i < count; i++) many[lengths[from + i]]++;
        many[0] = 0;
        for (int i = 1; i < 16; i++) starts[i] = starts[i - 1] + many[i - 1];
        for (int i = 0; i < count; i++) if (lengths[from + i] != 0) signs[starts[lengths[from + i]]++] = i;
        return new int[][] {many, signs};
    }

    private int sign(int[][] codes) throws DataFormatException {
        int code = 0, first = 0, index = 0;
        for (int length = 1; length < 16; length++) {
            code |= read(1);
            int count = codes[0][length];
            if (code - count < first) return codes[1][index + code - first];
            index += count;
            first = first + count << 1;
            code <<= 1;
        }
        throw new DataFormatException("invalid code");
    }

    private void fixed() throws DataFormatException {
        int[] lengths = new int[320];
        for (int i = 0; i < 288; i++) lengths[i] = i < 144 ? 8 : i < 256 ? 9 : i < 280 ? 7 : 8;
        for (int i = 288; i < 320; i++) lengths[i] = 5;
        data(codes(lengths, 0, 288), codes(lengths, 288, 30));
    }

    private void own() throws DataFormatException {
        int signs = read(5) + 257, places = read(5) + 1, count = read(4) + 4;
        int[] order = {16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15};
        int[] lengths = new int[19];
        for (int i = 0; i < count; i++) lengths[order[i]] = read(3);
        int[][] codes = codes(lengths, 0, 19);
        int[] all = new int[signs + places];
        for (int i = 0; i < all.length; ) {
            int sign = sign(codes);
            if (sign < 16) {
                all[i++] = sign;
                continue;
            }
            int value = sign == 16 ? all[i - 1] : 0;
            int times = sign == 16 ? 3 + read(2) : sign == 17 ? 3 + read(3) : 11 + read(7);
            for (; times > 0 && i < all.length; times--) all[i++] = value;
        }
        data(codes(all, 0, signs), codes(all, signs, places));
    }

    private void data(int[][] signs, int[][] places) throws DataFormatException {
        for (;;) {
            int sign = sign(signs);
            if (sign < 256) {
                put(sign);
                continue;
            }
            if (sign == 256) return;
            int code = sign - 257, more = code < 8 || code == 28 ? 0 : code / 4 - 1;
            int length = code == 28 ? 258 : code < 8 ? code + 3 : (4 + code % 4 << more) + 3 + read(more);
            code = sign(places);
            more = code < 4 ? 0 : code / 2 - 1;
            int back = code < 4 ? code + 1 : (2 + code % 2 << more) + 1 + read(more);
            if (back > size) throw new DataFormatException("invalid distance too far back");
            for (int i = 0; i < length; i++) put(out[size - back]);
        }
    }
}
