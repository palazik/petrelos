// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class UUID implements java.io.Serializable, Comparable<UUID> {
    private final long high, low;

    public UUID(long high, long low) {
        this.high = high;
        this.low = low;
    }

    public static UUID randomUUID() {
        Random random = new Random();
        return new UUID(random.nextLong() & ~0xf000L | 0x4000L, random.nextLong() & Long.MAX_VALUE >> 1 | Long.MIN_VALUE);
    }

    public static UUID fromString(String text) {
        String[] parts = text.split("-");
        if (parts.length != 5) throw new IllegalArgumentException("Invalid UUID string: " + text);
        long[] v = new long[5];
        for (int i = 0; i < 5; i++) v[i] = Long.parseLong(parts[i], 16);
        return new UUID(v[0] << 32 | v[1] << 16 | v[2], v[3] << 48 | v[4]);
    }

    private static String digits(long value, int count) {
        return Long.toHexString(1L << count * 4 | value & (1L << count * 4) - 1).substring(1);
    }

    public long getMostSignificantBits() { return high; }
    public long getLeastSignificantBits() { return low; }
    public int version() { return (int) (high >> 12 & 15); }
    public int hashCode() { return Long.hashCode(high ^ low); }
    public boolean equals(Object other) { return other instanceof UUID && ((UUID) other).high == high && ((UUID) other).low == low; }

    public int compareTo(UUID other) {
        return high != other.high ? Long.compare(high, other.high) : Long.compare(low, other.low);
    }

    public String toString() {
        return digits(high >> 32, 8) + "-" + digits(high >> 16, 4) + "-" + digits(high, 4) + "-"
            + digits(low >> 48, 4) + "-" + digits(low, 12);
    }
    public static UUID nameUUIDFromBytes(byte[] name) {
        byte[] hash;
        try {
            hash = java.security.MessageDigest.getInstance("MD5").digest(name);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new InternalError("MD5 not supported", e);
        }
        hash[6] = (byte) (hash[6] & 15 | 0x30);
        hash[8] = (byte) (hash[8] & 63 | 0x80);
        java.nio.ByteBuffer all = java.nio.ByteBuffer.wrap(hash);
        return new UUID(all.getLong(), all.getLong());
    }

    public int variant() { return (int) (low >>> 64 - (low >>> 62) & low >> 63); }
    private void petrelTimed() { if (version() != 1) throw new UnsupportedOperationException("Not a time-based UUID"); }
    public long timestamp() { petrelTimed(); return (high & 0xfffL) << 48 | (high >> 16 & 0xffffL) << 32 | high >>> 32; }
    public int clockSequence() { petrelTimed(); return (int) ((low & 0x3fff000000000000L) >>> 48); }
    public long node() { petrelTimed(); return low & 0xffffffffffffL; }
}
