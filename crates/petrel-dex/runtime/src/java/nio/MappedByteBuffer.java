// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

public class MappedByteBuffer extends ByteBuffer {
    private MappedByteBuffer(byte[] bytes) {
        super(bytes, 0, bytes.length, true);
    }

    public static MappedByteBuffer petrelOf(byte[] bytes) { return new MappedByteBuffer(bytes); }
    public final MappedByteBuffer load() { return this; }
    public final boolean isLoaded() { return true; }
    public final MappedByteBuffer force() { return this; }
}
