// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.media.ExifInterface.Tag;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * Changes what a camera wrote into a photo. Old parts stay where they are, because some of them count from there (the
 * camera's own notes); what does not fit in its old place goes to the end. What is taken away is blanked in the file.
 */
final class ExifWriter {
    /** Comments begin with the name of their letters. */
    static final String PLAIN = "ASCII\0\0\0";
    static final HashSet<String> COMMAS = new HashSet<>(Arrays.asList(ExifInterface.TAG_DIGITAL_ZOOM_RATIO, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_SUBJECT_DISTANCE, ExifInterface.TAG_F_NUMBER));
    private static final int CAMERA = 0x8769, PLACE = 0x8825;
    private static final String WRONG = "ExifInterface only supports saving attributes for JPEG, PNG, and WebP formats.";

    /** A table in the file: its lines, each of 12 bytes, and where the next table is. */
    private static final class Table {
        final ArrayList<byte[]> lines = new ArrayList<>();
        int from, next;
        boolean moves;
    }

    private byte[] data;
    private boolean little;

    private ExifWriter(byte[] data) { this.data = data; }

    /** A value as it is kept. Throws if that cannot be written. */
    static String tidy(Tag tag, String value) {
        if (tag.type == 5 || tag.type == 10) {
            if (tag.name.equals(ExifInterface.TAG_GPS_TIMESTAMP) && value.indexOf(':') > 0) {
                String[] all = value.split(":");
                if (all.length != 3) throw new NumberFormatException(value);
                value = Integer.parseInt(all[0]) + "/1," + Integer.parseInt(all[1]) + "/1," + Integer.parseInt(all[2]) + "/1";
            }
            StringBuilder out = new StringBuilder();
            for (String one : value.split(",")) {
                if (out.length() > 0) out.append(',');
                out.append(one.indexOf('/') > 0 ? one.trim() : Math.round(Double.parseDouble(one.trim()) * 10000) + "/10000");
            }
            value = out.toString();
        }
        new ExifWriter(null).bytes(value, tag, tag.type);
        return value;
    }

    private void number(ByteArrayOutputStream out, long value, int wide) { for (int i = 0; i < wide; i++) out.write((int) (value >> 8 * (little ? i : wide - 1 - i))); }

    private static long within(String text, long least, long most) {
        long out = Long.parseLong(text.trim());
        if (out < least || out > most) throw new NumberFormatException(text);
        return out;
    }

    private byte[] bytes(String value, Tag tag, int type) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (type == 2 || type == 7) {
            byte[] text = value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if (tag.name.equals(ExifInterface.TAG_USER_COMMENT)) for (int i = 0; i < PLAIN.length(); i++) out.write(PLAIN.charAt(i));
            out.write(text, 0, text.length);
            if (type == 2) out.write(0);
            return out.toByteArray();
        }
        for (String one : value.split(",")) {
            if (type == 5 || type == 10) {
                int line = one.indexOf('/');
                long least = type == 5 ? 0 : Integer.MIN_VALUE, most = type == 5 ? 0xffffffffL : Integer.MAX_VALUE;
                number(out, within(one.substring(0, line), least, most), 4);
                number(out, within(one.substring(line + 1), least, most), 4);
            } else {
                int wide = ExifInterface.WIDE[type];
                number(out, within(one, 0, (1L << 8 * wide) - 1), wide);
            }
        }
        return out.toByteArray();
    }

    private static int at(byte[] data, int i) { return data[i] & 255; }
    private int number(byte[] data, int i, int wide) { int out = 0; for (int k = 0; k < wide; k++) out |= at(data, i + k) << 8 * (little ? k : wide - 1 - k); return out; }
    private void put(byte[] data, int i, int value, int wide) { for (int k = 0; k < wide; k++) data[i + k] = (byte) (value >> 8 * (little ? k : wide - 1 - k)); }

    private Table table(int from) {
        Table out = new Table();
        out.from = from;
        if (from == 0) return out;
        int count = number(data, from, 2);
        for (int i = from + 2; i < from + 2 + 12 * count; i += 12) out.lines.add(Arrays.copyOfRange(data, i, i + 12));
        out.next = number(data, from + 2 + 12 * count, 4);
        return out;
    }

    private byte[] line(Table table, int code) {
        for (byte[] one : table.lines) if (number(one, 0, 2) == code) return one;
        return null;
    }

    private int size(byte[] line) {
        int type = number(line, 2, 2);
        return type <= 0 || type >= ExifInterface.WIDE.length ? 0 : ExifInterface.WIDE[type] * number(line, 4, 4);
    }

    private int end(byte[] more) {
        int at = data.length + (data.length & 1);
        data = Arrays.copyOf(data, at + more.length);
        System.arraycopy(more, 0, data, at, more.length);
        return at;
    }

    /** Nobody shall find there what was taken away. */
    private void blank(byte[] line) { if (size(line) > 4) Arrays.fill(data, number(line, 8, 4), number(line, 8, 4) + size(line), (byte) 0); }

    private void drop(Table table, int code) {
        byte[] old = line(table, code);
        if (old == null) return;
        blank(old);
        table.lines.remove(old);
        table.moves = true;
    }

    private void set(Table table, Tag tag, String value) {
        byte[] old = line(table, tag.code);
        int type = tag.type, was = old == null ? 0 : number(old, 2, 2);
        if (type == 3 && was == 4 || type == 4 && was == 3) type = was;
        byte[] now;
        try {
            now = bytes(value, tag, type);
        } catch (NumberFormatException e) {
            now = bytes(value, tag, type = 4);
        }
        int many = now.length / ExifInterface.WIDE[type];
        if (old != null && was == type && size(old) == now.length) {
            if (now.length > 4) System.arraycopy(now, 0, data, number(old, 8, 4), now.length);
            else {
                System.arraycopy(now, 0, old, 8, now.length);
                lineBack(table, old);
            }
            return;
        }
        if (old != null) drop(table, tag.code);
        byte[] line = new byte[12];
        put(line, 0, tag.code, 2);
        put(line, 2, type, 2);
        put(line, 4, many, 4);
        if (now.length > 4) put(line, 8, end(now), 4);
        else System.arraycopy(now, 0, line, 8, now.length);
        add(table, line);
    }

    /** Lines are in the order of their numbers. */
    private void add(Table table, byte[] line) {
        int i = 0;
        while (i < table.lines.size() && number(table.lines.get(i), 0, 2) < number(line, 0, 2)) i++;
        table.lines.add(i, line);
        table.moves = true;
    }

    private void lineBack(Table table, byte[] line) {
        if (!table.moves) System.arraycopy(line, 0, data, table.from + 2 + 12 * table.lines.indexOf(line), 12);
    }

    /** Writes a table that has more or fewer lines than before to the end, and says where it is now. */
    private int settle(Table table) {
        if (!table.moves) return table.from;
        if (table.from != 0) Arrays.fill(data, table.from, table.from + 6 + 12 * number(data, table.from, 2), (byte) 0);
        byte[] out = new byte[6 + 12 * table.lines.size()];
        put(out, 0, table.lines.size(), 2);
        for (int i = 0; i < table.lines.size(); i++) System.arraycopy(table.lines.get(i), 0, out, 2 + 12 * i, 12);
        put(out, out.length - 4, table.next, 4);
        return end(out);
    }

    private void join(Table main, int code, Table table) {
        byte[] line = line(main, code);
        if (!table.moves) return;
        int at = settle(table);
        if (line == null) {
            line = new byte[12];
            put(line, 0, code, 2);
            put(line, 2, 4, 2);
            put(line, 4, 1, 4);
            put(line, 8, at, 4);
            add(main, line);
        } else {
            put(line, 8, at, 4);
            lineBack(main, line);
        }
    }

    private static byte[] change(byte[] old, Map<String, String> changes) {
        ExifWriter it = new ExifWriter(old == null ? new byte[] {'M', 'M', 0, 42, 0, 0, 0, 0} : old.clone());
        it.little = it.data[0] == 'I';
        Table main = it.table(it.number(it.data, 4, 4));
        byte[] camera = it.line(main, CAMERA), place = it.line(main, PLACE);
        Table[] all = {main, it.table(camera == null ? 0 : it.number(camera, 8, 4)), it.table(place == null ? 0 : it.number(place, 8, 4))};
        for (Map.Entry<String, String> one : changes.entrySet()) {
            Tag tag = ExifInterface.TAGS.get(one.getKey());
            for (int i = 0; i < all.length; i++) {
                if (i == tag.table && one.getValue() != null) it.set(all[i], tag, one.getValue());
                // The first two tables share their numbers, and some programs mistake one for the other.
                else if (i == tag.table || i < 2 && tag.table < 2) it.drop(all[i], tag.code);
            }
        }
        it.join(main, CAMERA, all[1]);
        it.join(main, PLACE, all[2]);
        if (main.moves) {
            int at = it.settle(main);
            it.put(it.data, 4, at, 4);
        }
        return it.data;
    }

    private static byte[] change(byte[] file, int from, int to, Map<String, String> changes) throws IOException {
        try {
            return change(from < 0 ? null : Arrays.copyOfRange(file, from, to), changes);
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            throw new IOException("What is in the photo already cannot be read", e);
        }
    }

    private static boolean says(byte[] data, int i, String text) {
        for (int k = 0; k < text.length(); k++) if (i + k >= data.length || at(data, i + k) != text.charAt(k)) return false;
        return true;
    }

    private static int big(byte[] data, int i, int wide) { int out = 0; for (int k = 0; k < wide; k++) out = out << 8 | at(data, i + k); return out; }
    private static int low(byte[] data, int i, int wide) { int out = 0; for (int k = 0; k < wide; k++) out |= at(data, i + k) << 8 * k; return out; }
    private static byte[] numbers(int value, int wide, boolean little) { byte[] out = new byte[wide]; for (int k = 0; k < wide; k++) out[k] = (byte) (value >> 8 * (little ? k : wide - 1 - k)); return out; }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] one : parts) out.write(one, 0, one.length);
        return out.toByteArray();
    }

    private static byte[] text(String text) { return text.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1); }
    private static byte[] from(byte[] data, int start) { return Arrays.copyOfRange(data, start, data.length); }

    static byte[] write(byte[] file, Map<String, String> changes) throws IOException {
        try {
            if (file.length > 2 && at(file, 0) == 0xff && at(file, 1) == 0xd8) return jpeg(file, changes);
            if (says(file, 0, "RIFF") && says(file, 8, "WEBP")) return webp(file, changes);
            if (says(file, 1, "PNG\r\n")) return png(file, changes);
        } catch (IndexOutOfBoundsException e) {
            throw new IOException("The photo ends too early", e);
        }
        throw new IOException(WRONG);
    }

    private static byte[] jpeg(byte[] file, Map<String, String> changes) throws IOException {
        int from = -1, to = 2;
        for (int i = 2; at(file, i) == 0xff && at(file, i + 1) != 0xda && at(file, i + 1) != 0xd9; i += 2 + big(file, i + 2, 2)) {
            if (at(file, i + 1) != 0xe1 || !says(file, i + 4, "Exif\0")) continue;
            from = i;
            to = i + 2 + big(file, i + 2, 2);
            break;
        }
        byte[] data = change(file, from < 0 ? -1 : from + 10, to, changes);
        if (data.length + 8 > 0xffff) throw new IOException("There is no room for that in a JPEG photo");
        return join(Arrays.copyOf(file, from < 0 ? 2 : from), new byte[] {-1, (byte) 0xe1}, numbers(data.length + 8, 2, false), text("Exif\0\0"), data, from(file, to));
    }

    private static byte[] png(byte[] file, Map<String, String> changes) throws IOException {
        // A new one goes behind the head, which is as long in every file.
        int from = -1, to = 33;
        for (int i = 8; i + 12 <= file.length; i += 12 + big(file, i, 4)) {
            if (!says(file, i + 4, "eXIf")) continue;
            from = i;
            to = i + 12 + big(file, i, 4);
            break;
        }
        byte[] data = change(file, from < 0 ? -1 : from + 8, to - 4, changes), named = join(text("eXIf"), data);
        CRC32 sum = new CRC32();
        sum.update(named);
        return join(Arrays.copyOf(file, from < 0 ? to : from), numbers(data.length, 4, false), named, numbers((int) sum.getValue(), 4, false), from(file, to));
    }

    private static byte[] webp(byte[] file, Map<String, String> changes) throws IOException {
        List<byte[]> parts = new ArrayList<>();
        byte[] head = null, data = null;
        int wide = 0, high = 0;
        boolean glass = false;
        for (int i = 12; i + 8 <= file.length; ) {
            int size = low(file, i + 4, 4), next = Math.min(file.length, i + 8 + size + (size & 1));
            byte[] part = Arrays.copyOfRange(file, i, next);
            if (says(file, i, "VP8X")) head = part;
            else if (says(file, i, "EXIF") && data == null) {
                int skip = says(file, i + 8, "Exif\0") ? 14 : 8;
                data = change(file, i + skip, i + 8 + size, changes);
            } else parts.add(part);
            if (says(file, i, "VP8 ")) {
                wide = low(file, i + 14, 2) & 0x3fff;
                high = low(file, i + 16, 2) & 0x3fff;
            } else if (says(file, i, "VP8L")) {
                int bits = low(file, i + 9, 4);
                wide = (bits & 0x3fff) + 1;
                high = (bits >>> 14 & 0x3fff) + 1;
                glass = (bits & 1 << 28) != 0;
            }
            i = next;
        }
        if (data == null) data = change(file, -1, 0, changes);
        // Only files with a long head may have more than the picture.
        if (head == null) head = join(text("VP8X"), numbers(10, 4, true), new byte[] {(byte) (glass ? 16 : 0), 0, 0, 0}, numbers(wide - 1, 3, true), numbers(high - 1, 3, true));
        head[8] |= 8;
        byte[] exif = join(text("EXIF"), numbers(data.length, 4, true), data, new byte[data.length & 1]);
        // What was said about the photo in other words comes last, as the format asks for.
        int at = parts.size();
        while (at > 0 && says(parts.get(at - 1), 0, "XMP ")) at--;
        parts.add(at, exif);
        parts.add(0, head);
        byte[] all = join(parts.toArray(new byte[0][]));
        return join(text("RIFF"), numbers(all.length + 4, 4, true), text("WEBP"), all);
    }
}
