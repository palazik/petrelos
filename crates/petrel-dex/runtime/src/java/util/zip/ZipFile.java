// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;

/** An archive as a file. What is in it is read once, and unpacked when somebody asks for it. */
public class ZipFile implements Closeable {
    public static final int OPEN_READ = 1, OPEN_DELETE = 4;

    private static final class Place {
        int at, packed, size, method;
    }

    private final String name;
    private final LinkedHashMap<String, ZipEntry> entries = new LinkedHashMap<>();
    private final LinkedHashMap<String, Place> places = new LinkedHashMap<>();
    private byte[] all;

    public ZipFile(String name) throws IOException { this(new File(name)); }
    public ZipFile(File file) throws IOException { this(file, OPEN_READ); }

    public ZipFile(File file, int mode) throws IOException {
        name = file.getPath();
        all = petrel.Files.all(name);
        int end = all.length - 22;
        while (end >= 0 && end > all.length - 65600 && number(end, 4) != 0x06054b50) end--;
        if (end < 0 || number(end, 4) != 0x06054b50) throw new ZipException("File too short to be a zip file: " + all.length);
        int count = number(end + 10, 2), at = number(end + 16, 4);
        for (int i = 0; i < count; i++) {
            if (at < 0 || at + 46 > all.length || number(at, 4) != 0x02014b50) throw new ZipException("The list of files is broken");
            Place place = new Place();
            place.method = number(at + 10, 2);
            place.packed = number(at + 20, 4);
            place.size = number(at + 24, 4);
            place.at = number(at + 42, 4);
            int letters = number(at + 28, 2);
            ZipEntry entry = new ZipEntry(new String(all, at + 46, letters, java.nio.charset.StandardCharsets.UTF_8));
            entry.setMethod(place.method);
            entry.setCrc(number(at + 16, 4) & 0xffffffffL);
            entry.setSize(place.size & 0xffffffffL);
            entry.setCompressedSize(place.packed & 0xffffffffL);
            entries.put(entry.getName(), entry);
            places.put(entry.getName(), place);
            at += 46 + letters + number(at + 30, 2) + number(at + 32, 2);
        }
    }

    private int number(int at, int size) {
        int value = 0;
        for (int i = size - 1; i >= 0; i--) value = value << 8 | all[at + i] & 255;
        return value;
    }

    public String getName() { return name; }
    public int size() { return entries.size(); }
    public Enumeration<? extends ZipEntry> entries() { return Collections.enumeration(entries.values()); }
    public java.util.stream.Stream<? extends ZipEntry> stream() { return entries.values().stream(); }

    public ZipEntry getEntry(String name) {
        ZipEntry entry = entries.get(name);
        return entry != null ? entry : entries.get(name + "/");
    }

    public InputStream getInputStream(ZipEntry entry) throws IOException {
        if (all == null) throw new IllegalStateException("zip file closed");
        Place place = places.get(entry.getName());
        if (place == null) return null;
        int from = place.at + 30 + number(place.at + 26, 2) + number(place.at + 28, 2);
        if (from < 0 || place.packed < 0 || from > all.length - place.packed) throw new ZipException(entry.getName() + " is broken");
        InputStream packed = new ByteArrayInputStream(all, from, place.packed);
        if (place.method == ZipOutputStream.STORED) return packed;
        if (place.method != ZipOutputStream.DEFLATED) throw new ZipException("An unknown way to pack: " + place.method);
        return new InflaterInputStream(packed, new Inflater(true));
    }

    public void close() { all = null; }
}
