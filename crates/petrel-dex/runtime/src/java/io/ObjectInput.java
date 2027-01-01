// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public interface ObjectInput extends DataInput, AutoCloseable {
    Object readObject() throws ClassNotFoundException, IOException;
    int read() throws IOException;
    int read(byte[] out) throws IOException;
    int read(byte[] out, int start, int count) throws IOException;
    long skip(long count) throws IOException;
    int available() throws IOException;
    void close() throws IOException;
}
