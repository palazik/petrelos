// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;

/** Writes an archive. */
public class ZipOutputStream extends FilterOutputStream {
    public static final int STORED = 0, DEFLATED = 8;

    private final ArrayList<ZipEntry> entries = new ArrayList<>();
    private final ArrayList<Integer> places = new ArrayList<>();
    private ByteArrayOutputStream data;
    private int at, level = Deflater.DEFAULT_COMPRESSION, method = DEFLATED;
    private boolean finished;

    public ZipOutputStream(OutputStream out) {
        super(out);
    }

    public void setLevel(int level) { this.level = level; }
    public void setMethod(int method) { this.method = method; }
    public void setComment(String text) {}

    private void number(int value, int size) throws IOException {
        for (int i = 0; i < size; i++, value >>= 8) out.write(value & 255);
        at += size;
    }

    public void putNextEntry(ZipEntry entry) throws IOException {
        closeEntry();
        entries.add(entry);
        data = new ByteArrayOutputStream();
    }

    public void write(int value) throws IOException { write(new byte[] {(byte) value}, 0, 1); }

    public void write(byte[] bytes, int start, int count) throws IOException {
        if (data == null) throw new ZipException("no current ZIP entry");
        data.write(bytes, start, count);
    }

    /** What is the same before a file and in the list at the end. */
    private void describe(ZipEntry entry) throws IOException {
        Calendar time = Calendar.getInstance();
        if (entry.getTime() >= 0) time.setTimeInMillis(entry.getTime());
        number(20, 2);
        number(0x800, 2);
        number(entry.getMethod(), 2);
        number(time.get(Calendar.HOUR_OF_DAY) << 11 | time.get(Calendar.MINUTE) << 5 | time.get(Calendar.SECOND) / 2, 2);
        number(time.get(Calendar.YEAR) - 1980 << 9 | time.get(Calendar.MONTH) + 1 << 5 | time.get(Calendar.DATE), 2);
        number((int) entry.getCrc(), 4);
        number((int) entry.getCompressedSize(), 4);
        number((int) entry.getSize(), 4);
        number(entry.getName().getBytes().length, 2);
        number(0, 2);
    }

    private void name(ZipEntry entry) throws IOException {
        byte[] name = entry.getName().getBytes();
        out.write(name);
        at += name.length;
    }

    public void closeEntry() throws IOException {
        if (data == null) return;
        ZipEntry entry = entries.get(entries.size() - 1);
        byte[] bytes = data.toByteArray();
        data = null;
        CRC32 crc = new CRC32();
        crc.update(bytes);
        entry.setCrc(crc.getValue());
        entry.setSize(bytes.length);
        if (entry.getMethod() < 0) entry.setMethod(method);
        if (entry.getMethod() == DEFLATED) {
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            DeflaterOutputStream packs = new DeflaterOutputStream(packed, new Deflater(level, true));
            packs.write(bytes);
            packs.close();
            bytes = packed.toByteArray();
        }
        entry.setCompressedSize(bytes.length);
        places.add(at);
        number(0x04034b50, 4);
        describe(entry);
        name(entry);
        out.write(bytes);
        at += bytes.length;
    }

    public void finish() throws IOException {
        if (finished) return;
        finished = true;
        closeEntry();
        int start = at;
        for (int i = 0; i < entries.size(); i++) {
            number(0x02014b50, 4);
            number(20, 2);
            describe(entries.get(i));
            number(0, 2);
            number(0, 2);
            number(0, 2);
            number(0, 4);
            number(places.get(i), 4);
            name(entries.get(i));
        }
        int size = at - start;
        number(0x06054b50, 4);
        number(0, 4);
        number(entries.size(), 2);
        number(entries.size(), 2);
        number(size, 4);
        number(start, 4);
        number(0, 2);
    }

    public void close() throws IOException {
        finish();
        super.close();
    }
}
