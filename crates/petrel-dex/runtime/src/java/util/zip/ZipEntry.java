// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

public class ZipEntry implements Cloneable {
    public static final int STORED = 0, DEFLATED = 8;

    private final String name;
    private long size = -1, packed = -1, crc = -1, time = -1;
    private int method = -1;
    private String comment;

    public ZipEntry(String name) {
        this.name = java.util.Objects.requireNonNull(name);
    }

    public ZipEntry(ZipEntry other) {
        name = other.name;
        size = other.size;
        packed = other.packed;
        crc = other.crc;
        time = other.time;
        method = other.method;
        comment = other.comment;
    }

    public String getName() { return name; }
    public boolean isDirectory() { return name.endsWith("/"); }
    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }
    public long getCompressedSize() { return packed; }
    public void setCompressedSize(long size) { packed = size; }
    public long getCrc() { return crc; }
    public void setCrc(long crc) { this.crc = crc; }
    public long getTime() { return time; }
    public void setTime(long time) { this.time = time; }
    public int getMethod() { return method; }
    public void setMethod(int method) { this.method = method; }
    public String getComment() { return comment; }
    public void setComment(String text) { comment = text; }
    public byte[] getExtra() { return null; }
    public void setExtra(byte[] bytes) {}
    public String toString() { return name; }
    public int hashCode() { return name.hashCode(); }
    public Object clone() { return new ZipEntry(this); }
}
