// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class BitSet implements Cloneable, java.io.Serializable {
    private long[] words;

    public BitSet() {
        this(64);
    }

    public BitSet(int bits) {
        words = new long[(bits + 63) / 64];
    }

    private long word(int i) {
        return i < words.length ? words[i] : 0;
    }

    public void set(int bit) {
        if (bit < 0) throw new IndexOutOfBoundsException("bitIndex < 0: " + bit);
        if (bit >> 6 >= words.length) words = Arrays.copyOf(words, Math.max(words.length * 2, (bit >> 6) + 1));
        words[bit >> 6] |= 1L << bit;
    }

    public void clear(int bit) {
        if (bit >> 6 < words.length) words[bit >> 6] &= ~(1L << bit);
    }

    public void set(int bit, boolean on) { if (on) set(bit); else clear(bit); }
    public void set(int start, int end) { for (int i = start; i < end; i++) set(i); }
    public void set(int start, int end, boolean on) { for (int i = start; i < end; i++) set(i, on); }
    public void clear(int start, int end) { for (int i = start; i < end; i++) clear(i); }
    public void clear() { words = new long[1]; }
    public boolean get(int bit) { return (word(bit >> 6) & 1L << bit) != 0; }
    public void flip(int bit) { set(bit, !get(bit)); }
    public void flip(int start, int end) { for (int i = start; i < end; i++) flip(i); }
    public boolean isEmpty() { return length() == 0; }
    public int size() { return words.length * 64; }

    public int cardinality() {
        int count = 0;
        for (long word : words) count += Long.bitCount(word);
        return count;
    }

    public int length() {
        for (int i = words.length - 1; i >= 0; i--) {
            if (words[i] != 0) return i * 64 + 64 - Long.numberOfLeadingZeros(words[i]);
        }
        return 0;
    }

    public int nextSetBit(int from) {
        for (int i = from, end = words.length * 64; i < end; i++) {
            if ((i & 63) == 0 && words[i >> 6] == 0) i += 63;
            else if (get(i)) return i;
        }
        return -1;
    }

    public int nextClearBit(int from) {
        while (get(from)) from++;
        return from;
    }

    public static BitSet valueOf(long[] words) {
        BitSet out = new BitSet();
        out.words = words.clone();
        return out;
    }

    public static BitSet valueOf(byte[] bytes) {
        BitSet out = new BitSet(8 * bytes.length);
        for (int i = 0; i < 8 * bytes.length; i++) if ((bytes[i / 8] >> i % 8 & 1) != 0) out.set(i);
        return out;
    }

    public byte[] toByteArray() {
        byte[] out = new byte[(length() + 7) / 8];
        for (int i = nextSetBit(0); i >= 0; i = nextSetBit(i + 1)) out[i / 8] |= 1 << i % 8;
        return out;
    }

    public long[] toLongArray() { return Arrays.copyOf(words, (length() + 63) / 64); }

    private void grow(BitSet other) {
        if (words.length < other.words.length) words = Arrays.copyOf(words, other.words.length);
    }

    public void or(BitSet other) { grow(other); for (int i = 0; i < words.length; i++) words[i] |= other.word(i); }
    public void and(BitSet other) { for (int i = 0; i < words.length; i++) words[i] &= other.word(i); }
    public void andNot(BitSet other) { for (int i = 0; i < words.length; i++) words[i] &= ~other.word(i); }
    public void xor(BitSet other) { grow(other); for (int i = 0; i < words.length; i++) words[i] ^= other.word(i); }

    public boolean intersects(BitSet other) {
        for (int i = 0; i < words.length; i++) if ((words[i] & other.word(i)) != 0) return true;
        return false;
    }

    public boolean equals(Object other) {
        if (!(other instanceof BitSet)) return false;
        BitSet set = (BitSet) other;
        for (int i = 0; i < Math.max(words.length, set.words.length); i++) if (word(i) != set.word(i)) return false;
        return true;
    }

    public int hashCode() {
        long hash = 1234;
        for (int i = 0; i < words.length; i++) hash ^= words[i] * (i + 1);
        return (int) (hash >> 32 ^ hash);
    }

    public Object clone() {
        BitSet copy = new BitSet();
        copy.words = words.clone();
        return copy;
    }

    public String toString() {
        StringJoiner out = new StringJoiner(", ", "{", "}");
        for (int i = nextSetBit(0); i >= 0; i = nextSetBit(i + 1)) out.add(String.valueOf(i));
        return out.toString();
    }
    public static BitSet valueOf(java.nio.LongBuffer from) {
        java.nio.LongBuffer part = from.slice();
        long[] all = new long[part.remaining()];
        part.get(all);
        return valueOf(all);
    }

    public static BitSet valueOf(java.nio.ByteBuffer from) {
        java.nio.ByteBuffer part = from.slice();
        byte[] all = new byte[part.remaining()];
        part.get(all);
        return valueOf(all);
    }

    public BitSet get(int start, int end) {
        if (start < 0 || end < start) throw new IndexOutOfBoundsException("fromIndex: " + start + " > toIndex: " + end);
        BitSet out = new BitSet();
        for (int i = nextSetBit(start); i >= 0 && i < end; i = nextSetBit(i + 1)) out.set(i - start);
        return out;
    }

    public int previousSetBit(int from) {
        for (int i = Math.min(from, size() - 1); i >= 0; i--) if (get(i)) return i;
        return -1;
    }

    public int previousClearBit(int from) {
        for (int i = from; i >= 0; i--) if (!get(i)) return i;
        return -1;
    }

    public java.util.stream.IntStream stream() {
        int[] out = new int[cardinality()];
        for (int i = nextSetBit(0), n = 0; i >= 0; i = nextSetBit(i + 1)) out[n++] = i;
        return java.util.stream.IntStream.of(out);
    }
}
