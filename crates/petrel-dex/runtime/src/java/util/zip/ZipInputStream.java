// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Reads the whole archive, because only its list at the end says where everything is. */
public class ZipInputStream extends InflaterInputStream {
    private byte[] all;
    private int list, left;
    private InputStream now;

    public ZipInputStream(InputStream in) {
        super(in, new Inflater(true));
    }

    private int number(int at, int size) throws IOException {
        if (at < 0 || at + size > all.length) throw new ZipException("the archive is damaged");
        int value = 0;
        for (int i = size - 1; i >= 0; i--) value = value << 8 | all[at + i] & 255;
        return value;
    }

    public ZipEntry getNextEntry() throws IOException {
        if (all == null) {
            all = in.readAllBytes();
            int end = all.length - 22;
            while (end >= 0 && number(end, 4) != 0x06054b50) end--;
            if (end < 0) return null;
            left = number(end + 10, 2);
            list = number(end + 16, 4);
        }
        now = null;
        if (left-- <= 0) return null;
        if (number(list, 4) != 0x02014b50) throw new ZipException("the archive is damaged");
        int method = number(list + 10, 2), packed = number(list + 20, 4), size = number(list + 24, 4);
        int length = number(list + 28, 2), place = number(list + 42, 4);
        number(list + 46, length);
        ZipEntry entry = new ZipEntry(new String(all, list + 46, length));
        entry.setMethod(method);
        entry.setSize(size);
        entry.setCompressedSize(packed);
        entry.setCrc(number(list + 16, 4) & 0xffffffffL);
        list += 46 + length + number(list + 30, 2) + number(list + 32, 2);
        int start = place + 30 + number(place + 26, 2) + number(place + 28, 2);
        if (start < 0 || packed < 0 || start + packed > all.length) throw new ZipException("the archive is damaged");
        now = new ByteArrayInputStream(all, start, packed);
        if (method == ZipEntry.DEFLATED) now = new InflaterInputStream(now, new Inflater(true));
        return entry;
    }

    public void closeEntry() { now = null; }
    public int read(byte[] out, int start, int count) throws IOException { return now == null ? -1 : now.read(out, start, count); }
    public int available() { return now == null ? 0 : 1; }
}
