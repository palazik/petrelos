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
    /** The name of each, and how else it is called. From the seventh on Rust knows them by this name. */
    private static final String[][] NAMES = {
        {"UTF-8", "UTF8", "unicode-1-1-utf-8"}, {"ISO-8859-1", "latin1", "l1", "ISO8859_1", "ISO8859-1", "ISO_8859-1", "8859_1", "cp819", "IBM819"},
        {"US-ASCII", "ASCII", "ISO646-US", "646", "us", "cp367"}, {"UTF-16BE", "UTF_16BE", "X-UTF-16BE"}, {"UTF-16LE", "UTF_16LE", "X-UTF-16LE"}, {"UTF-16", "UTF_16", "unicode"},
        {"windows-1250", "cp1250", "cp5346"},
        {"windows-1251", "cp1251", "ansi-1251", "cp5347"},
        {"windows-1252", "cp1252", "ibm-1252", "ibm1252", "cp5348"},
        {"windows-1253", "cp1253", "cp5349"},
        {"windows-1254", "cp1254", "cp5350"},
        {"windows-1255", "cp1255"},
        {"windows-1256", "cp1256"},
        {"windows-1257", "cp1257", "cp5353"},
        {"windows-1258", "cp1258"},
        {"ISO-8859-2", "ISO8859_2", "latin2", "l2", "8859_2"},
        {"ISO-8859-3", "ISO8859_3", "latin3", "l3", "8859_3"},
        {"ISO-8859-4", "ISO8859_4", "latin4", "l4", "8859_4"},
        {"ISO-8859-5", "ISO8859_5", "cyrillic", "8859_5"},
        {"ISO-8859-6", "ISO8859_6", "arabic", "8859_6"},
        {"ISO-8859-7", "ISO8859_7", "greek", "8859_7"},
        {"ISO-8859-8", "ISO8859_8", "hebrew", "8859_8"},
        {"ISO-8859-13", "ISO8859_13", "8859_13"},
        {"ISO-8859-15", "ISO8859_15", "latin-9", "latin9", "l9", "8859_15"},
        {"KOI8-R", "koi8_r", "koi8", "cskoi8r"},
        {"KOI8-U", "koi8_u"},
        {"IBM866", "cp866", "ibm-866", "866", "csIBM866"},
        {"x-MacRoman", "MacRoman", "macintosh"},
        {"TIS-620", "tis620", "windows-874", "cp874"},
        {"GBK", "cp936", "windows-936"},
        {"GB2312", "gb2312-80", "euc-cn", "euc_cn", "euccn", "x-euc-cn"},
        {"GB18030", "gb18030-2022"},
        {"Big5", "csBig5", "cp950"},
        {"EUC-JP", "euc_jp", "eucjp", "eucjis", "x-eucjp", "x-euc-jp"},
        {"EUC-KR", "euc_kr", "euckr", "ksc5601", "ks_c_5601-1987", "ksc_5601", "cp949"},
        {"Shift_JIS", "sjis", "shift-jis", "x-sjis", "ms_kanji", "csShiftJIS", "cp932", "windows-31j", "ms932"},
    };
    private static final Charset[] ALL = new Charset[NAMES.length];

    /** From here on letters can take two bytes. */
    private static final int PAIRS = 29;

    /** What the machine calls it: the place in the list above. */
    public final int kind;

    private Charset(int kind) {
        this.kind = kind;
    }

    private static void check(String name) {
        if (name == null) throw new IllegalArgumentException("Null charset name");
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(c < 128 && Character.isLetterOrDigit(c)) && (i == 0 || "-+:_.".indexOf(c) < 0)) throw new IllegalCharsetNameException(name);
        }
        if (name.isEmpty()) throw new IllegalCharsetNameException(name);
    }

    private static Charset find(String name) {
        for (int i = 0; i < NAMES.length; i++) {
            for (String one : NAMES[i]) {
                if (!one.equalsIgnoreCase(name)) continue;
                if (ALL[i] == null) ALL[i] = new Charset(i);
                return ALL[i];
            }
        }
        return null;
    }

    public static Charset named(String name) throws UnsupportedEncodingException {
        Charset found = find(name);
        if (found == null) throw new UnsupportedEncodingException(name);
        return found;
    }

    public static Charset forName(String name) {
        check(name);
        Charset found = find(name);
        if (found == null) throw new UnsupportedCharsetException(name);
        return found;
    }

    public static boolean isSupported(String name) {
        check(name);
        return find(name) != null;
    }

    public static Charset forName(String name, Charset or) { return find(name) == null ? or : find(name); }
    public String displayName(java.util.Locale locale) { return name(); }
    public final boolean isRegistered() { return true; }
    public static Charset defaultCharset() { return forName("UTF-8"); }

    public static SortedMap<String, Charset> availableCharsets() {
        TreeMap<String, Charset> all = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] names : NAMES) all.put(names[0], forName(names[0]));
        return all;
    }

    /** How many of these bytes are whole letters. The rest waits for more. */
    public int petrelWhole(byte[] bytes, int size) {
        if (kind == 1 || kind == 2 || kind > 5 && kind < PAIRS) return size;
        if (kind >= PAIRS) {
            int at = 0;
            while (at < size) {
                int value = bytes[at] & 255;
                boolean one = value < 0x81 || value == 0xff || kind == NAMES.length - 1 && value >= 0xa0 && value < 0xe0;
                int count = one ? 1 : kind == PAIRS + 2 && at + 1 < size && bytes[at + 1] >= '0' && bytes[at + 1] <= '9' ? 4 : 2;
                if (at + count > size) return at;
                at += count;
            }
            return size;
        }
        if (kind > 2) return size & ~1;
        for (int back = 1; back <= 3 && back <= size; back++) {
            int value = bytes[size - back] & 255;
            if (value < 0x80) return size;
            if (value >= 0xc0) return back < (value >= 0xf0 ? 4 : value >= 0xe0 ? 3 : 2) ? size - back : size;
        }
        return size;
    }

    boolean petrelSingle() { return kind > 5 && kind < PAIRS; }
    public String name() { return NAMES[kind][0]; }
    public String displayName() { return NAMES[kind][0]; }
    public String toString() { return NAMES[kind][0]; }
    public Set<String> aliases() { return Collections.unmodifiableSet(new java.util.HashSet<>(java.util.Arrays.asList(NAMES[kind]).subList(1, NAMES[kind].length))); }
    public boolean canEncode() { return true; }
    public boolean contains(Charset other) { return kind == 0 || kind > 2 && kind < 6 || other == this || other.kind == 2; }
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
