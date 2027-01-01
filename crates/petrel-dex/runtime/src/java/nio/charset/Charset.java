// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.charset;

import java.io.UnsupportedEncodingException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.util.Collections;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

public final class Charset implements Comparable<Charset> {
    private static final String[] NAMES = {"UTF-8", "ISO-8859-1", "US-ASCII", "UTF-16BE", "UTF-16LE", "UTF-16"};
    private static final Charset[] ALL = new Charset[NAMES.length];

    /** What the machine calls it: the place in the list above. */
    public final int kind;

    private Charset(int kind) {
        this.kind = kind;
    }

    private static Charset find(String name) {
        String plain = name.toUpperCase();
        if (plain.equals("UTF8")) plain = "UTF-8";
        if (plain.equals("LATIN1") || plain.equals("ISO8859_1") || plain.equals("WINDOWS-1252")) plain = "ISO-8859-1";
        if (plain.equals("ASCII")) plain = "US-ASCII";
        for (int i = 0; i < NAMES.length; i++) {
            if (!NAMES[i].equals(plain)) continue;
            if (ALL[i] == null) ALL[i] = new Charset(i);
            return ALL[i];
        }
        return null;
    }

    public static Charset named(String name) throws UnsupportedEncodingException {
        Charset found = find(name);
        if (found == null) throw new UnsupportedEncodingException(name);
        return found;
    }

    public static Charset forName(String name) {
        Charset found = find(name);
        if (found == null) throw new UnsupportedCharsetException(name);
        return found;
    }

    public static boolean isSupported(String name) { return find(name) != null; }
    public static Charset defaultCharset() { return forName("UTF-8"); }

    public static SortedMap<String, Charset> availableCharsets() {
        TreeMap<String, Charset> all = new TreeMap<>();
        for (String name : NAMES) all.put(name, forName(name));
        return all;
    }

    /** How many of these bytes are whole letters. The rest waits for more. */
    public int petrelWhole(byte[] bytes, int size) {
        if (kind == 1 || kind == 2) return size;
        if (kind > 2) return size & ~1;
        for (int back = 1; back <= 3 && back <= size; back++) {
            int value = bytes[size - back] & 255;
            if (value < 0x80) return size;
            if (value >= 0xc0) return back < (value >= 0xf0 ? 4 : value >= 0xe0 ? 3 : 2) ? size - back : size;
        }
        return size;
    }

    public String name() { return NAMES[kind]; }
    public String displayName() { return NAMES[kind]; }
    public String toString() { return NAMES[kind]; }
    public Set<String> aliases() { return Collections.emptySet(); }
    public boolean canEncode() { return true; }
    public boolean contains(Charset other) { return kind == 0 || kind > 2 || other == this; }
    public CharsetDecoder newDecoder() { return new CharsetDecoder(this); }
    public CharsetEncoder newEncoder() { return new CharsetEncoder(this); }
    public ByteBuffer encode(String text) { return ByteBuffer.wrap(text.getBytes(this)); }
    public ByteBuffer encode(CharBuffer text) { return encode(text.toString()); }
    public int compareTo(Charset other) { return name().compareToIgnoreCase(other.name()); }

    public CharBuffer decode(ByteBuffer bytes) {
        byte[] all = new byte[bytes.remaining()];
        bytes.get(all);
        return CharBuffer.wrap(new String(all, this).toCharArray());
    }
}
