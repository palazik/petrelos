// SPDX-License-Identifier: GPL-3.0-or-later
package java.math;

import java.util.Arrays;
import java.util.Random;

/** A whole number of any size: a sign and 32 bits in each part, the smallest first. */
public class BigInteger extends Number implements Comparable<BigInteger> {
    public static final BigInteger ZERO = new BigInteger(0, new int[0]);
    public static final BigInteger ONE = valueOf(1);
    public static final BigInteger TWO = valueOf(2);
    public static final BigInteger TEN = valueOf(10);
    private static final long LOW = 0xffffffffL;

    private final int sign;
    private final int[] parts;

    private BigInteger(int sign, int[] parts) {
        int size = parts.length;
        while (size > 0 && parts[size - 1] == 0) size--;
        this.parts = size == parts.length ? parts : Arrays.copyOf(parts, size);
        this.sign = size == 0 ? 0 : sign;
    }

    private BigInteger(BigInteger other) {
        sign = other.sign;
        parts = other.parts;
    }

    public BigInteger(String text) {
        this(text, 10);
    }

    public BigInteger(String text, int base) {
        this(parse(text, base));
    }

    public BigInteger(byte[] bytes) {
        this(fromBytes(bytes));
    }

    public BigInteger(int sign, byte[] bytes) {
        this(sign, magnitude(bytes));
    }

    public BigInteger(int bits, Random random) {
        this(1, magnitude(random(bits, random)));
    }

    private static byte[] random(int bits, Random random) {
        byte[] bytes = new byte[(bits + 7) / 8];
        random.nextBytes(bytes);
        if (bits % 8 != 0) bytes[0] &= (1 << bits % 8) - 1;
        return bytes;
    }

    private static int[] magnitude(byte[] bytes) {
        int[] out = new int[(bytes.length + 3) / 4];
        for (int i = 0; i < bytes.length; i++) out[i / 4] |= (bytes[bytes.length - 1 - i] & 255) << i % 4 * 8;
        return out;
    }

    private static BigInteger fromBytes(byte[] bytes) {
        if (bytes.length == 0) throw new NumberFormatException("Zero length BigInteger");
        BigInteger out = new BigInteger(1, magnitude(bytes));
        return bytes[0] >= 0 ? out : out.subtract(ONE.shiftLeft(bytes.length * 8));
    }

    private static BigInteger parse(String text, int base) {
        int at = text.startsWith("-") || text.startsWith("+") ? 1 : 0;
        if (at == text.length()) throw new NumberFormatException("Zero length BigInteger");
        int[] out = new int[(text.length() - at) / 6 + 1];
        int size = 0;
        for (int i = at; i < text.length(); i++) {
            long carry = Character.digit(text.charAt(i), base);
            if (carry < 0) throw new NumberFormatException("For input string: \"" + text + "\"");
            for (int k = 0; k < size; k++) {
                carry += (out[k] & LOW) * base;
                out[k] = (int) carry;
                carry >>>= 32;
            }
            if (carry != 0) {
                if (size == out.length) out = Arrays.copyOf(out, size * 2 + 1);
                out[size++] = (int) carry;
            }
        }
        return new BigInteger(text.startsWith("-") ? -1 : 1, out);
    }

    public static BigInteger valueOf(long value) {
        long size = Math.abs(value);
        return new BigInteger(value < 0 ? -1 : 1, new int[] {(int) size, (int) (size >>> 32)});
    }

    private static int compare(int[] a, int[] b) {
        if (a.length != b.length) return a.length < b.length ? -1 : 1;
        for (int i = a.length - 1; i >= 0; i--) {
            if (a[i] != b[i]) return (a[i] & LOW) < (b[i] & LOW) ? -1 : 1;
        }
        return 0;
    }

    private static int[] plus(int[] a, int[] b) {
        if (a.length < b.length) return plus(b, a);
        int[] out = new int[a.length + 1];
        long carry = 0;
        for (int i = 0; i < a.length; i++) {
            carry += (a[i] & LOW) + (i < b.length ? b[i] & LOW : 0);
            out[i] = (int) carry;
            carry >>>= 32;
        }
        out[a.length] = (int) carry;
        return out;
    }

    /** Only for a that is not smaller than b. */
    private static int[] minus(int[] a, int[] b) {
        int[] out = new int[a.length];
        long carry = 0;
        for (int i = 0; i < a.length; i++) {
            carry += (a[i] & LOW) - (i < b.length ? b[i] & LOW : 0);
            out[i] = (int) carry;
            carry >>= 32;
        }
        return out;
    }

    public BigInteger add(BigInteger other) {
        if (sign == 0) return other;
        if (other.sign == 0) return this;
        if (sign == other.sign) return new BigInteger(sign, plus(parts, other.parts));
        int side = compare(parts, other.parts);
        if (side == 0) return ZERO;
        return side > 0 ? new BigInteger(sign, minus(parts, other.parts)) : new BigInteger(other.sign, minus(other.parts, parts));
    }

    public BigInteger subtract(BigInteger other) { return add(other.negate()); }
    public BigInteger negate() { return new BigInteger(-sign, parts); }
    public BigInteger abs() { return sign < 0 ? negate() : this; }
    public int signum() { return sign; }

    public BigInteger multiply(BigInteger other) {
        int[] a = parts, b = other.parts, out = new int[a.length + b.length];
        for (int i = 0; i < a.length; i++) {
            long carry = 0, x = a[i] & LOW;
            for (int k = 0; k < b.length; k++) {
                carry += x * (b[k] & LOW) + (out[i + k] & LOW);
                out[i + k] = (int) carry;
                carry >>>= 32;
            }
            out[i + b.length] = (int) carry;
        }
        return new BigInteger(sign * other.sign, out);
    }

    /** Divides by a number of one part, in place. Returns the rest. */
    private static int divide(int[] a, int by) {
        long rest = 0;
        for (int i = a.length - 1; i >= 0; i--) {
            long part = rest << 32 | a[i] & LOW;
            long q = Long.divideUnsigned(part, by & LOW);
            a[i] = (int) q;
            rest = part - q * (by & LOW);
        }
        return (int) rest;
    }

    public BigInteger[] divideAndRemainder(BigInteger other) {
        if (other.sign == 0) throw new ArithmeticException("BigInteger divide by zero");
        if (compare(parts, other.parts) < 0) return new BigInteger[] {ZERO, this};
        int n = other.parts.length;
        if (n == 1) {
            int[] out = parts.clone();
            int rest = divide(out, other.parts[0]);
            return new BigInteger[] {new BigInteger(sign * other.sign, out), new BigInteger(sign, new int[] {rest})};
        }
        // Long division. The divisor is shifted until its first bit is set, so that each guess is nearly right.
        int shift = Integer.numberOfLeadingZeros(other.parts[n - 1]);
        int[] b = other.abs().shiftLeft(shift).parts;
        int[] a = Arrays.copyOf(abs().shiftLeft(shift).parts, parts.length + 1);
        int[] out = new int[a.length - n];
        long top = b[n - 1] & LOW, next = b[n - 2] & LOW;
        for (int i = out.length - 1; i >= 0; i--) {
            long head = (long) a[i + n] << 32 | a[i + n - 1] & LOW;
            long q = Long.divideUnsigned(head, top), rest = head - q * top;
            while (q > LOW || Long.compareUnsigned(q * next, rest << 32 | a[i + n - 2] & LOW) > 0) {
                q--;
                rest += top;
                if (rest > LOW) break;
            }
            long carry = 0, borrow = 0;
            for (int k = 0; k < n; k++) {
                carry += q * (b[k] & LOW);
                borrow += (a[i + k] & LOW) - (carry & LOW);
                a[i + k] = (int) borrow;
                borrow >>= 32;
                carry >>>= 32;
            }
            borrow += (a[i + n] & LOW) - carry;
            a[i + n] = (int) borrow;
            if (borrow < 0) {
                q--;
                carry = 0;
                for (int k = 0; k < n; k++) {
                    carry += (a[i + k] & LOW) + (b[k] & LOW);
                    a[i + k] = (int) carry;
                    carry >>>= 32;
                }
                a[i + n] += (int) carry;
            }
            out[i] = (int) q;
        }
        BigInteger rest = new BigInteger(1, a).shiftRight(shift);
        return new BigInteger[] {new BigInteger(sign * other.sign, out), sign < 0 ? rest.negate() : rest};
    }

    public BigInteger divide(BigInteger other) { return divideAndRemainder(other)[0]; }
    public BigInteger remainder(BigInteger other) { return divideAndRemainder(other)[1]; }

    public BigInteger mod(BigInteger other) {
        if (other.sign <= 0) throw new ArithmeticException("BigInteger: modulus not positive");
        BigInteger rest = remainder(other);
        return rest.sign < 0 ? rest.add(other) : rest;
    }

    public BigInteger pow(int power) {
        if (power < 0) throw new ArithmeticException("Negative exponent");
        BigInteger out = ONE, square = this;
        for (; power > 0; power >>= 1) {
            if ((power & 1) != 0) out = out.multiply(square);
            if (power > 1) square = square.multiply(square);
        }
        return out;
    }

    public BigInteger modPow(BigInteger power, BigInteger by) {
        if (power.sign < 0) return modInverse(by).modPow(power.negate(), by);
        BigInteger out = ONE.mod(by), square = mod(by);
        for (int i = 0; i < power.bitLength(); i++) {
            if (power.testBit(i)) out = out.multiply(square).mod(by);
            square = square.multiply(square).mod(by);
        }
        return out;
    }

    public BigInteger modInverse(BigInteger by) {
        BigInteger a = mod(by), b = by, x = ONE, y = ZERO;
        while (a.sign != 0) {
            BigInteger[] q = b.divideAndRemainder(a);
            BigInteger next = y.subtract(q[0].multiply(x));
            b = a;
            a = q[1];
            y = x;
            x = next;
        }
        if (!b.equals(ONE)) throw new ArithmeticException("BigInteger not invertible.");
        return y.mod(by);
    }

    public BigInteger gcd(BigInteger other) {
        BigInteger a = abs(), b = other.abs();
        while (b.sign != 0) {
            BigInteger rest = a.remainder(b);
            a = b;
            b = rest;
        }
        return a;
    }

    public BigInteger sqrt() {
        if (sign < 0) throw new ArithmeticException("Negative BigInteger");
        if (sign == 0) return this;
        BigInteger guess = ONE.shiftLeft((bitLength() + 1) / 2);
        for (;;) {
            BigInteger better = guess.add(divide(guess)).shiftRight(1);
            if (better.compareTo(guess) >= 0) return guess;
            guess = better;
        }
    }

    public BigInteger shiftLeft(int by) {
        if (by < 0) return shiftRight(-by);
        if (sign == 0) return this;
        int[] out = new int[parts.length + by / 32 + 1];
        int bits = by % 32;
        for (int i = 0; i < parts.length; i++) {
            long part = (parts[i] & LOW) << bits;
            out[i + by / 32] |= (int) part;
            out[i + by / 32 + 1] = (int) (part >>> 32);
        }
        return new BigInteger(sign, out);
    }

    public BigInteger shiftRight(int by) {
        if (by < 0) return shiftLeft(-by);
        if (sign < 0) return not().shiftRight(by).not();
        int skip = by / 32, bits = by % 32;
        if (skip >= parts.length) return ZERO;
        int[] out = new int[parts.length - skip];
        for (int i = 0; i < out.length; i++) {
            long part = parts[i + skip] & LOW;
            if (i + skip + 1 < parts.length) part |= (long) parts[i + skip + 1] << 32;
            out[i] = (int) (part >>> bits);
        }
        return new BigInteger(1, out);
    }

    /** A part as if the number were written with endless bits before it. */
    private int part(int i) {
        if (sign >= 0) return i < parts.length ? parts[i] : 0;
        if (i >= parts.length) return -1;
        int k = 0;
        while (parts[k] == 0) k++;
        return i < k ? 0 : i == k ? -parts[i] : ~parts[i];
    }

    private static BigInteger fromParts(int[] bits) {
        if (bits[bits.length - 1] >= 0) return new BigInteger(1, bits);
        int carry = 1;
        for (int i = 0; i < bits.length; i++) {
            bits[i] = ~bits[i] + carry;
            if (bits[i] != 0) carry = 0;
        }
        return new BigInteger(-1, bits);
    }

    private BigInteger mix(BigInteger other, int how) {
        int[] out = new int[Math.max(parts.length, other.parts.length) + 1];
        for (int i = 0; i < out.length; i++) {
            int a = part(i), b = other.part(i);
            out[i] = how == 0 ? a & b : how == 1 ? a | b : a ^ b;
        }
        return fromParts(out);
    }

    public BigInteger and(BigInteger other) { return mix(other, 0); }
    public BigInteger or(BigInteger other) { return mix(other, 1); }
    public BigInteger xor(BigInteger other) { return mix(other, 2); }
    public BigInteger not() { return negate().subtract(ONE); }
    public BigInteger andNot(BigInteger other) { return and(other.not()); }
    public boolean testBit(int bit) { return (part(bit / 32) >>> bit % 32 & 1) != 0; }
    public BigInteger setBit(int bit) { return or(ONE.shiftLeft(bit)); }
    public BigInteger clearBit(int bit) { return andNot(ONE.shiftLeft(bit)); }
    public BigInteger flipBit(int bit) { return xor(ONE.shiftLeft(bit)); }

    public int bitLength() {
        if (sign < 0) return not().bitLength();
        return sign == 0 ? 0 : parts.length * 32 - Integer.numberOfLeadingZeros(parts[parts.length - 1]);
    }

    public int bitCount() {
        int count = 0;
        for (int part : sign < 0 ? not().parts : parts) count += Integer.bitCount(part);
        return count;
    }

    public int getLowestSetBit() {
        for (int i = 0; i < parts.length; i++) if (parts[i] != 0) return i * 32 + Integer.numberOfTrailingZeros(parts[i]);
        return -1;
    }

    public boolean isProbablePrime(int sure) {
        BigInteger value = abs();
        if (value.compareTo(TWO) < 0) return false;
        if (!value.testBit(0)) return value.equals(TWO);
        BigInteger one = value.subtract(ONE);
        int twos = one.getLowestSetBit();
        BigInteger odd = one.shiftRight(twos);
        for (int base : new int[] {2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37}) {
            BigInteger x = valueOf(base).modPow(odd, value);
            if (valueOf(base).mod(value).sign == 0 || x.equals(ONE) || x.equals(one)) continue;
            boolean prime = false;
            for (int i = 1; i < twos && !prime; i++) {
                x = x.multiply(x).mod(value);
                prime = x.equals(one);
            }
            if (!prime) return false;
        }
        return true;
    }

    public BigInteger nextProbablePrime() {
        BigInteger next = add(ONE);
        while (!next.isProbablePrime(50)) next = next.add(ONE);
        return next;
    }

    public byte[] toByteArray() {
        byte[] out = new byte[bitLength() / 8 + 1];
        for (int i = 0; i < out.length; i++) out[out.length - 1 - i] = (byte) (part(i / 4) >> i % 4 * 8);
        return out;
    }

    public int intValue() { return part(0); }
    public long longValue() { return (long) part(1) << 32 | part(0) & LOW; }
    public double doubleValue() { return bitLength() < 64 ? (double) longValue() : Double.parseDouble(toString()); }
    public float floatValue() { return bitLength() < 64 ? (float) longValue() : Float.parseFloat(toString()); }
    public BigInteger max(BigInteger other) { return compareTo(other) >= 0 ? this : other; }
    public BigInteger min(BigInteger other) { return compareTo(other) <= 0 ? this : other; }

    public long longValueExact() {
        if (bitLength() > 63) throw new ArithmeticException("BigInteger out of long range");
        return longValue();
    }

    public int intValueExact() {
        if (bitLength() > 31) throw new ArithmeticException("BigInteger out of int range");
        return intValue();
    }

    public int compareTo(BigInteger other) {
        return sign != other.sign ? Integer.compare(sign, other.sign) : sign * compare(parts, other.parts);
    }

    public boolean equals(Object other) { return other instanceof BigInteger && compareTo((BigInteger) other) == 0; }

    public int hashCode() {
        int hash = 0;
        for (int i = parts.length - 1; i >= 0; i--) hash = 31 * hash + parts[i];
        return hash * sign;
    }

    public String toString() { return toString(10); }

    public String toString(int base) {
        if (sign == 0) return "0";
        // As many digits at once as fit in one part.
        int chunk = base, digits = 1;
        while ((long) chunk * base < 1L << 31) {
            chunk *= base;
            digits++;
        }
        int[] rest = parts.clone();
        StringBuilder out = new StringBuilder();
        for (int size = rest.length; size > 0; ) {
            int part = divide(rest, chunk);
            while (size > 0 && rest[size - 1] == 0) size--;
            for (int i = 0; i < digits && (size > 0 || part != 0); i++, part /= base) out.append(Character.forDigit(part % base, base));
        }
        return out.append(sign < 0 ? "-" : "").reverse().toString();
    }
    public BigInteger(byte[] bytes, int start, int count) { this(java.util.Arrays.copyOfRange(bytes, start, start + count)); }
    public BigInteger(int sign, byte[] bytes, int start, int count) { this(sign, java.util.Arrays.copyOfRange(bytes, start, start + count)); }
    public BigInteger(int bits, int sure, java.util.Random random) { this(1, probablePrime(bits, random).toByteArray()); }

    public static BigInteger probablePrime(int bits, java.util.Random random) {
        if (bits < 2) throw new ArithmeticException("bitLength < 2");
        for (;;) {
            BigInteger one = new BigInteger(bits, random).setBit(bits - 1);
            if (bits > 2) one = one.setBit(0);
            if (one.isProbablePrime(100)) return one;
        }
    }

    public BigInteger parallelMultiply(BigInteger by) { return multiply(by); }

    public BigInteger[] sqrtAndRemainder() {
        BigInteger root = sqrt();
        return new BigInteger[] {root, subtract(root.multiply(root))};
    }

    private int small(int bits, String name) {
        if (bitLength() >= bits) throw new ArithmeticException("BigInteger out of " + name + " range");
        return intValue();
    }

    public short shortValueExact() { return (short) small(16, "short"); }
    public byte byteValueExact() { return (byte) small(8, "byte"); }
}
