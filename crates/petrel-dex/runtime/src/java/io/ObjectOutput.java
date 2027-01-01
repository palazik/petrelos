// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public interface ObjectOutput extends DataOutput, AutoCloseable {
    void writeObject(Object value) throws IOException;
    void flush() throws IOException;
    void close() throws IOException;
}
